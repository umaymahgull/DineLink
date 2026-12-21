package com.dinelink.core.data;

import com.dinelink.core.model.Bill;
import com.dinelink.core.model.BillStatus;
import com.dinelink.core.model.Review;
import com.dinelink.core.model.SessionStatus;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.WriteBatch;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Bills and reviews.
 *   bills/{sessionId}          -> one bill per table visit (amounts, payment method, status)
 *   reviews/{sessionId_uid}    -> one star rating + comment per guest per visit
 * Payments are only RECORDED (cash, card, bank transfer); the app never takes real money.
 */
public class BillRepository {

    /** Listens to the bill of one table visit (null until someone requests payment). */
    public static ListenerRegistration observeBill(String sessionId, DataCallback<Bill> callback) {
        return FirebaseFirestore.getInstance()
                .collection("bills").document(sessionId)
                .addSnapshotListener(FirestoreListeners.document(Bill.class, "bill", callback));
    }

    /** Waiter side: every bill waiting for the waiter to confirm payment. */
    public static ListenerRegistration observeRequestedBills(DataCallback<List<Bill>> callback) {
        return FirebaseFirestore.getInstance()
                .collection("bills")
                .whereEqualTo("status", BillStatus.PAYMENT_REQUESTED)
                .addSnapshotListener(FirestoreListeners.list(Bill.class, "requested bills", callback));
    }

    /**
     * Guest presses "Request payment".
     *   step 1: if the bill does not exist yet, create it with status "open"
     *           (the security rules only allow a guest to CREATE an open bill)
     *   step 2: update it to status "payment_requested" with the amounts and payment method
     */
    public static Task<Void> requestPayment(String sessionId, String tableId, Bill bill, String method,
                                            String reference, String uid) {
        DocumentReference billDoc = FirebaseFirestore.getInstance().collection("bills").document(sessionId);

        Task<Void> createIfMissing = billDoc.get().continueWithTask(task -> {
            if (!task.isSuccessful()) throw task.getException();
            if (task.getResult() != null && task.getResult().exists()) return Tasks.forResult(null);

            Map<String, Object> newBill = amountsOf(bill);
            newBill.put("sessionId", sessionId);
            newBill.put("tableId", tableId);
            newBill.put("status", BillStatus.OPEN);
            return billDoc.set(newBill);
        });

        return createIfMissing.continueWithTask(task -> {
            if (!task.isSuccessful()) throw task.getException();
            Map<String, Object> changes = amountsOf(bill);
            changes.put("status", BillStatus.PAYMENT_REQUESTED);
            changes.put("paymentMethod", method);
            changes.put("paymentReference", reference);
            changes.put("requestedBy", uid);
            changes.put("requestedAt", FieldValue.serverTimestamp());
            return billDoc.update(changes);
        });
    }

    /** The money fields of a bill, ready to be saved in Firestore. */
    private static Map<String, Object> amountsOf(Bill bill) {
        Map<String, Object> fields = new HashMap<>();
        fields.put("subtotal", bill.subtotal);
        fields.put("serviceCharge", bill.serviceCharge);
        fields.put("tax", bill.tax);
        fields.put("tipPercent", bill.tipPercent);
        fields.put("tipAmount", bill.tipAmount);
        fields.put("total", bill.total);
        fields.put("splitMode", bill.splitMode);
        fields.put("splitCount", bill.splitCount);
        return fields;
    }

    /** Guest presses "Edit request": the bill goes back to "open". */
    public static Task<Void> reopen(String sessionId) {
        return FirebaseFirestore.getInstance().collection("bills").document(sessionId)
                .update("status", BillStatus.OPEN);
    }

    /**
     * Waiter confirms the payment. Three documents change together in one batch
     * (either all three are saved, or none):
     *   bills/{sessionId}    -> paid
     *   sessions/{sessionId} -> closed
     *   tables/{tableId}     -> closed, ready for the next guests
     */
    public static Task<Void> confirmPayment(String sessionId, String tableId, String waiterUid) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        WriteBatch batch = db.batch();

        Map<String, Object> bill = new HashMap<>();
        bill.put("status", BillStatus.PAID);
        bill.put("paidAt", FieldValue.serverTimestamp());
        bill.put("confirmedBy", waiterUid);
        batch.update(db.collection("bills").document(sessionId), bill);

        Map<String, Object> session = new HashMap<>();
        session.put("status", SessionStatus.CLOSED);
        session.put("closedAt", FieldValue.serverTimestamp());
        batch.update(db.collection("sessions").document(sessionId), session);

        batch.update(db.collection("tables").document(tableId), TableRepository.closedTableFields());
        return batch.commit();
    }

    // ---------------- reviews ----------------

    /** Guest rates the visit (1 to 5 stars) after paying. */
    public static Task<Void> submitReview(String sessionId, String uid, int tableNumber, int rating, String comment) {
        Map<String, Object> review = new HashMap<>();
        review.put("sessionId", sessionId);
        review.put("uid", uid);
        review.put("tableNumber", tableNumber);
        review.put("rating", rating);
        review.put("comment", comment == null ? "" : comment);
        review.put("createdAt", FieldValue.serverTimestamp());
        return FirebaseFirestore.getInstance().collection("reviews").document(sessionId + "_" + uid).set(review);
    }

    /** Owner dashboard: the 50 newest reviews. */
    public static ListenerRegistration observeRecentReviews(DataCallback<List<Review>> callback) {
        return FirebaseFirestore.getInstance()
                .collection("reviews")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .addSnapshotListener(FirestoreListeners.list(Review.class, "reviews", callback));
    }
}
