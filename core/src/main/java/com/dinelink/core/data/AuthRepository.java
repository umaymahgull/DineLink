package com.dinelink.core.data;

import com.dinelink.core.model.Role;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Sign-in with Firebase Authentication.
 *   Guests   -> anonymous sign-in (no password needed)
 *   Customers -> email + password or Google (see GoogleSignInHelper in the guest module)
 *   Staff    -> email + password
 * Every signed-in person also has a profile document users/{uid} in Firestore that stores the role.
 *
 * About Task and continueWithTask:
 *   Firebase calls return a Task (a job that finishes later).
 *   "taskA.continueWithTask(t -> taskB)" means: when A has finished, start B.
 */
public class AuthRepository {

    /** The Firebase Authentication object. */
    public static FirebaseAuth auth() {
        return FirebaseAuth.getInstance();
    }

    /** The signed-in user, or null if nobody is signed in. */
    public static FirebaseUser user() {
        return FirebaseAuth.getInstance().getCurrentUser();
    }

    /** The signed-in user's id, or null. */
    public static String uid() {
        FirebaseUser user = user();
        return user == null ? null : user.getUid();
    }

    /** The default guest name, e.g. "Guest A3F" (first 3 letters of the user id). */
    public static String defaultGuestName(String uid) {
        if (uid == null || uid.length() < 3) return "Guest";
        return "Guest " + uid.substring(0, 3).toUpperCase(Locale.US);
    }

    /**
     * Guest app start-up:
     *   step 1: sign in anonymously (only if nobody is signed in yet)
     *   step 2: make sure users/{uid} exists with role "guest"
     */
    public static Task<Void> ensureSignedIn() {
        Task<AuthResult> signInTask;
        if (user() != null) {
            signInTask = Tasks.forResult(null);            // already signed in: nothing to do
        } else {
            signInTask = auth().signInAnonymously();      // creates a new anonymous user
        }
        return signInTask.continueWithTask(task -> {
            if (!task.isSuccessful()) throw task.getException();
            return createGuestProfileIfMissing();
        });
    }

    /** Reads users/{uid}; if it does not exist yet, creates it with role "guest". */
    private static Task<Void> createGuestProfileIfMissing() {
        String uid = uid();
        DocumentReference profile = FirebaseFirestore.getInstance().collection("users").document(uid);
        return profile.get().continueWithTask(task -> {
            boolean exists = task.isSuccessful() && task.getResult() != null && task.getResult().exists();
            if (exists) return Tasks.forResult(null);

            Map<String, Object> data = new HashMap<>();
            data.put("role", Role.GUEST);
            data.put("displayName", defaultGuestName(uid));
            data.put("createdAt", FieldValue.serverTimestamp());
            data.put("allergenAvoid", new ArrayList<String>());
            return profile.set(data);
        });
    }

    // ------------------------------ customer ------------------------------

    /**
     * Turns the signed-in account into a "customer" (signed in with email or Google).
     * Creates users/{uid} if missing, or changes a guest profile to role "customer".
     * Gives back false (and changes nothing) if the account belongs to a staff member.
     */
    public static Task<Boolean> becomeCustomer(String name, String email) {
        String uid = uid();
        if (uid == null) return Tasks.forResult(false);
        DocumentReference profile = FirebaseFirestore.getInstance().collection("users").document(uid);

        return profile.get().continueWithTask(task -> {
            if (!task.isSuccessful()) throw task.getException();
            DocumentSnapshot snapshot = task.getResult();

            Map<String, Object> data = new HashMap<>();
            data.put("role", Role.CUSTOMER);
            if (email != null && !email.isEmpty()) data.put("email", email);

            if (snapshot != null && snapshot.exists()) {
                // The profile exists: staff accounts must stay staff
                String role = snapshot.getString("role");
                boolean isGuestOrCustomer = role == null || Role.GUEST.equals(role) || Role.CUSTOMER.equals(role);
                if (!isGuestOrCustomer) return Tasks.forResult(false);

                if (name != null && !name.trim().isEmpty()) data.put("displayName", name.trim());
                return profile.update(data).continueWith(t -> true);
            }

            // No profile yet: create it
            data.put("displayName", name != null && !name.trim().isEmpty() ? name.trim() : defaultGuestName(uid));
            data.put("createdAt", FieldValue.serverTimestamp());
            data.put("allergenAvoid", new ArrayList<String>());
            return profile.set(data).continueWith(t -> true);
        });
    }

    // ------------------------------ staff ------------------------------

    /** Staff sign-in with email and password. */
    public static Task<AuthResult> signIn(String email, String password) {
        return auth().signInWithEmailAndPassword(email, password);
    }

    /** New staff account: creates the login, then users/{uid} with role "pending" until the owner approves. */
    public static Task<Void> register(String name, String email, String password) {
        return auth().createUserWithEmailAndPassword(email, password).continueWithTask(task -> {
            if (!task.isSuccessful()) throw task.getException();
            return createPendingDoc(name, email);
        });
    }

    /** Creates users/{uid} with role "pending" for the signed-in staff account. */
    public static Task<Void> createPendingDoc(String name, String email) {
        Map<String, Object> data = new HashMap<>();
        data.put("role", Role.PENDING);
        data.put("displayName", name);
        data.put("email", email);
        data.put("createdAt", FieldValue.serverTimestamp());
        data.put("allergenAvoid", new ArrayList<String>());
        return FirebaseFirestore.getInstance().collection("users").document(uid()).set(data);
    }

    /** Sends the "reset your password" email. */
    public static Task<Void> sendPasswordReset(String email) {
        return auth().sendPasswordResetEmail(email);
    }

    /** Signs the current user out. */
    public static void signOut() {
        auth().signOut();
    }
}
