package com.dinelink.core.data;

import com.dinelink.core.model.AppUser;
import com.dinelink.core.model.Role;
import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.Source;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * User profiles in the "users" collection:
 *   users/{uid}                       -> name, email, role (guest, customer, waiter, kitchen, owner...)
 *   users/{uid}/favourites/{itemId}   -> the dishes this user marked with a heart
 */
public class UserRepository {

    /** Listens to one user's profile (null when it does not exist). */
    public static ListenerRegistration observeUser(String uid, DataCallback<AppUser> callback) {
        return FirebaseFirestore.getInstance()
                .collection("users").document(uid)
                .addSnapshotListener(FirestoreListeners.document(AppUser.class, "user " + uid, callback));
    }

    /** Reads one user's profile once, straight from the server (not from the phone's cache). */
    public static Task<DocumentSnapshot> getUserFromServer(String uid) {
        return FirebaseFirestore.getInstance().collection("users").document(uid).get(Source.SERVER);
    }

    /** Saves some fields of my profile. merge() keeps the other fields. */
    public static Task<Void> update(String uid, Map<String, Object> fields) {
        return FirebaseFirestore.getInstance()
                .collection("users").document(uid)
                .set(fields, SetOptions.merge());
    }

    /** Saves the allergens this user wants to avoid (e.g. ["dairy", "nuts"]). */
    public static Task<Void> setAllergenAvoid(String uid, List<String> allergens) {
        Map<String, Object> fields = new HashMap<>();
        fields.put("allergenAvoid", allergens);
        return update(uid, fields);
    }

    // ---------------- favourites: users/{uid}/favourites/{itemId} ----------------

    /** Listens to my favourite dishes. Gives back the set of dish ids. */
    public static ListenerRegistration observeFavourites(String uid, DataCallback<Set<String>> callback) {
        return FirebaseFirestore.getInstance()
                .collection("users").document(uid)
                .collection("favourites")
                // the document id IS the dish id
                .addSnapshotListener(FirestoreListeners.query("favourites",
                        snapshot -> snapshot.getDocuments().stream()
                                .map(DocumentSnapshot::getId)
                                .collect(Collectors.toSet()),
                        null, callback));
    }

    /** Adds (favourite = true) or removes (false) a dish from my favourites. */
    public static Task<Void> setFavourite(String uid, String itemId, boolean favourite) {
        DocumentReference favouriteDoc = FirebaseFirestore.getInstance()
                .collection("users").document(uid)
                .collection("favourites").document(itemId);
        if (!favourite) {
            return favouriteDoc.delete();
        }
        Map<String, Object> data = new HashMap<>();
        data.put("addedAt", FieldValue.serverTimestamp());
        return favouriteDoc.set(data);
    }

    // ---------------- staff management (owner only) ----------------

    /** Owner: listens to every staff account (pending, waiter and kitchen). */
    public static ListenerRegistration observeStaff(DataCallback<List<AppUser>> callback) {
        return FirebaseFirestore.getInstance()
                .collection("users")
                .whereIn("role", Arrays.asList(Role.PENDING, Role.WAITER, Role.KITCHEN))
                .addSnapshotListener(FirestoreListeners.list(AppUser.class, "staff", null,
                        ArrayList::new, callback));
    }

    /** Owner changes a staff member's role. Only waiter, kitchen or pending are allowed from the app. */
    public static Task<Void> setRole(String uid, String role) {
        if (Role.OWNER.equals(role) || Role.GUEST.equals(role)) {
            throw new IllegalArgumentException("Role not allowed from the app: " + role);
        }
        return FirebaseFirestore.getInstance().collection("users").document(uid).update("role", role);
    }
}
