package com.dinelink.core.data;

import com.dinelink.core.model.DiningTable;
import com.dinelink.core.model.PrivateConfig;
import com.dinelink.core.model.SessionStatus;
import com.dinelink.core.model.TableStatus;
import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.WriteBatch;

import java.security.SecureRandom;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Restaurant tables in the "tables" collection, and opening / closing them.
 *   tables/{tableId}                  -> number, label, seats, status (open/closed), current sessionId
 *   tables/{tableId}/private/session  -> the table PIN (staff only)
 * Table ids are "T" + two digits, e.g. T04.
 */
public class TableRepository {

    /** Listens to one table (null when it does not exist). */
    public static ListenerRegistration observeTable(String tableId, DataCallback<DiningTable> callback) {
        return FirebaseFirestore.getInstance()
                .collection("tables").document(tableId)
                // missing or unreadable: null, so the screen shows "table not found"
                .addSnapshotListener(FirestoreListeners.document(DiningTable.class, "table " + tableId,
                        () -> null, () -> null, callback));
    }

    /** Listens to all tables, sorted by table number. */
    public static ListenerRegistration observeTables(DataCallback<List<DiningTable>> callback) {
        return FirebaseFirestore.getInstance()
                .collection("tables")
                .addSnapshotListener(FirestoreListeners.list(DiningTable.class, "tables",
                        Comparator.comparingInt((DiningTable t) -> t.number), null, callback));
    }

    /** Reads one table once. */
    public static Task<DocumentSnapshot> getTable(String tableId) {
        return FirebaseFirestore.getInstance().collection("tables").document(tableId).get();
    }

    /** Owner edits a table's label and seats. */
    public static Task<Void> saveTable(int number, String label, int seats) {
        Map<String, Object> fields = new HashMap<>();
        fields.put("number", number);
        fields.put("label", label);
        fields.put("seats", seats);
        return FirebaseFirestore.getInstance()
                .collection("tables").document(DiningTable.idForNumber(number))
                .set(fields, SetOptions.merge());
    }

    /** Owner adds a new table. New tables start closed. */
    public static Task<Void> createTable(int number, String label, int seats) {
        Map<String, Object> fields = new HashMap<>();
        fields.put("number", number);
        fields.put("label", label);
        fields.put("seats", seats);
        fields.put("status", TableStatus.CLOSED);
        fields.put("sessionId", null);
        fields.put("requirePin", true);
        return FirebaseFirestore.getInstance()
                .collection("tables").document(DiningTable.idForNumber(number))
                .set(fields);
    }

    /** Owner deletes a table. */
    public static Task<Void> deleteTable(String tableId) {
        return FirebaseFirestore.getInstance().collection("tables").document(tableId).delete();
    }

    /** A random 4-digit PIN such as "0482". */
    public static String newPin() {
        return String.format(Locale.US, "%04d", new SecureRandom().nextInt(10000));
    }

    /**
     * Waiter taps "Open table". Three writes are saved together in one batch:
     *   1. a new sessions/{newId} document (the visit, with the Wi-Fi details)
     *   2. tables/{tableId} becomes "open" and points to the new session
     *   3. tables/{tableId}/private/session stores the PIN guests must type
     */
    public static Task<Void> openTable(DiningTable table, int seats, PrivateConfig config, String pin,
                                       String waiterUid, String waiterName) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        WriteBatch batch = db.batch();
        DocumentReference sessionDoc = db.collection("sessions").document(); // new automatic id

        Map<String, String> wifi = new HashMap<>();
        wifi.put("ssid", config.wifiSsid == null ? "" : config.wifiSsid);
        wifi.put("password", config.wifiPassword == null ? "" : config.wifiPassword);

        Map<String, Object> session = new HashMap<>();
        session.put("tableId", table.id);
        session.put("tableNumber", table.number);
        session.put("status", SessionStatus.ACTIVE);
        session.put("openedBy", waiterUid);
        session.put("openedByName", waiterName);
        session.put("openedAt", FieldValue.serverTimestamp());
        session.put("requirePin", config.requirePin);
        session.put("wifi", wifi);
        session.put("seats", seats);
        batch.set(sessionDoc, session);

        Map<String, Object> tableChanges = new HashMap<>();
        tableChanges.put("status", TableStatus.OPEN);
        tableChanges.put("sessionId", sessionDoc.getId());
        tableChanges.put("openedAt", FieldValue.serverTimestamp());
        tableChanges.put("requirePin", config.requirePin);
        batch.update(db.collection("tables").document(table.id), tableChanges);

        Map<String, Object> pinDoc = new HashMap<>();
        pinDoc.put("pin", config.requirePin ? pin : "");
        pinDoc.put("requirePin", config.requirePin);
        batch.set(db.collection("tables").document(table.id).collection("private").document("session"), pinDoc);

        return batch.commit();
    }

    /** Closes a table without payment (walk-out, free meal...). The reason is saved for the owner. */
    public static Task<Void> closeTable(String tableId, String sessionId, String reason) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        WriteBatch batch = db.batch();

        Map<String, Object> session = new HashMap<>();
        session.put("status", SessionStatus.CLOSED);
        session.put("closedAt", FieldValue.serverTimestamp());
        session.put("closeReason", reason);
        batch.update(db.collection("sessions").document(sessionId), session);
        batch.update(db.collection("tables").document(tableId), closedTableFields());

        return batch.commit();
    }

    /** The fields that mark a table as closed (used here and by BillRepository.confirmPayment). */
    static Map<String, Object> closedTableFields() {
        Map<String, Object> fields = new HashMap<>();
        fields.put("status", TableStatus.CLOSED);
        fields.put("sessionId", null);
        fields.put("openedAt", null);
        return fields;
    }

    /** Staff only: reads the table's current PIN. */
    public static Task<DocumentSnapshot> getPrivateSession(String tableId) {
        return FirebaseFirestore.getInstance()
                .collection("tables").document(tableId)
                .collection("private").document("session")
                .get();
    }
}
