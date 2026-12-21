package com.dinelink.core.data;

import com.dinelink.core.model.Member;
import com.dinelink.core.model.Session;
import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A "session" is one visit to a table, from the moment the waiter opens it until it is paid.
 *   sessions/{sessionId}                -> table number, status (active/closed), Wi-Fi
 *   sessions/{sessionId}/members/{uid}  -> every guest who joined the table
 */
public class SessionRepository {

    /**
     * Guest joins a table: creates sessions/{sessionId}/members/{uid}.
     * The Firestore security rules check the PIN, so a wrong PIN makes this task fail.
     */
    public static Task<Void> joinSession(String sessionId, String uid, String name, String pin) {
        Map<String, Object> member = new HashMap<>();
        member.put("displayName", name);
        member.put("joinedAt", FieldValue.serverTimestamp());
        if (pin != null && !pin.isEmpty()) member.put("pin", pin);

        return FirebaseFirestore.getInstance()
                .collection("sessions").document(sessionId)
                .collection("members").document(uid)
                .set(member);
    }

    /** Reads my own member document once (it only exists if I already joined this table). */
    public static Task<DocumentSnapshot> getMyMembership(String sessionId, String uid) {
        return FirebaseFirestore.getInstance()
                .collection("sessions").document(sessionId)
                .collection("members").document(uid)
                .get();
    }

    /** Changes my name at the table. */
    public static Task<Void> updateMyName(String sessionId, String uid, String name) {
        return FirebaseFirestore.getInstance()
                .collection("sessions").document(sessionId)
                .collection("members").document(uid)
                .update("displayName", name);
    }

    /** Listens to one session document (null when it does not exist). */
    public static ListenerRegistration observeSession(String sessionId, DataCallback<Session> callback) {
        return FirebaseFirestore.getInstance()
                .collection("sessions").document(sessionId)
                .addSnapshotListener(FirestoreListeners.document(Session.class, "session " + sessionId, callback));
    }

    /** Listens to the list of guests sitting at the table. */
    public static ListenerRegistration observeMembers(String sessionId, DataCallback<List<Member>> callback) {
        return FirebaseFirestore.getInstance()
                .collection("sessions").document(sessionId)
                .collection("members")
                .addSnapshotListener(FirestoreListeners.list(Member.class, "members", callback));
    }
}
