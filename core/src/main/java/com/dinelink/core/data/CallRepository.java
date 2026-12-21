package com.dinelink.core.data;

import com.dinelink.core.model.CallStatus;
import com.dinelink.core.model.ServiceCall;
import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * "Call waiter" requests (water, bill, help) in the "serviceCalls" collection.
 * The document id is sessionId + "_" + type, so each table has at most one call of each type.
 */
public class CallRepository {

    /** Guest presses Water / Bill / Help. Writing the same id again simply re-opens the call. */
    public static Task<Void> callWaiter(String sessionId, String tableId, int tableNumber, String type) {
        Map<String, Object> call = new HashMap<>();
        call.put("tableId", tableId);
        call.put("tableNumber", tableNumber);
        call.put("sessionId", sessionId);
        call.put("type", type);
        call.put("status", CallStatus.OPEN);
        call.put("createdAt", FieldValue.serverTimestamp());
        call.put("updatedAt", FieldValue.serverTimestamp());

        return FirebaseFirestore.getInstance()
                .collection("serviceCalls").document(ServiceCall.idFor(sessionId, type))
                .set(call);
    }

    /** Guest side: the calls made from my table. */
    public static ListenerRegistration observeSessionCalls(String sessionId, DataCallback<List<ServiceCall>> callback) {
        return FirebaseFirestore.getInstance()
                .collection("serviceCalls")
                .whereEqualTo("sessionId", sessionId)
                .addSnapshotListener(FirestoreListeners.list(ServiceCall.class, "service calls", callback));
    }

    /** Waiter side: every open or acknowledged call, oldest first. */
    public static ListenerRegistration observeActiveCalls(DataCallback<List<ServiceCall>> callback) {
        return FirebaseFirestore.getInstance()
                .collection("serviceCalls")
                .whereIn("status", Arrays.asList(CallStatus.OPEN, CallStatus.ACKNOWLEDGED))
                // oldest first (a call that is still being saved has no time yet: put it last)
                .addSnapshotListener(FirestoreListeners.list(ServiceCall.class, "active calls",
                        Comparator.comparingLong(CallRepository::timeOf), null, callback));
    }

    private static long timeOf(ServiceCall call) {
        return call.updatedAt == null ? Long.MAX_VALUE : call.updatedAt.toDate().getTime();
    }

    /** Waiter taps "On my way". */
    public static Task<Void> acknowledge(String callId, String waiterUid) {
        Map<String, Object> changes = new HashMap<>();
        changes.put("status", CallStatus.ACKNOWLEDGED);
        changes.put("acknowledgedBy", waiterUid);
        changes.put("updatedAt", FieldValue.serverTimestamp());
        return FirebaseFirestore.getInstance().collection("serviceCalls").document(callId).update(changes);
    }

    /** Waiter taps "Done". */
    public static Task<Void> resolve(String callId) {
        Map<String, Object> changes = new HashMap<>();
        changes.put("status", CallStatus.RESOLVED);
        changes.put("updatedAt", FieldValue.serverTimestamp());
        return FirebaseFirestore.getInstance().collection("serviceCalls").document(callId).update(changes);
    }
}
