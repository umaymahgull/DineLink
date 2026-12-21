package com.dinelink.core.data;

import com.dinelink.core.model.PrivateConfig;
import com.dinelink.core.model.Restaurant;
import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.SetOptions;

import java.util.Map;

/**
 * Reads and writes the restaurant settings in the "config" collection:
 *   config/restaurant -> name, address, tax %, service charge %, tip options (everyone can read)
 *   config/private    -> Wi-Fi name + password, "require PIN" switch (staff only)
 */
public class ConfigRepository {

    /** Listens to config/restaurant. Calls back again whenever the owner changes a setting. */
    public static ListenerRegistration observeRestaurant(DataCallback<Restaurant> callback) {
        return FirebaseFirestore.getInstance()
                .collection("config").document("restaurant")
                // missing or unreadable: show default values instead
                .addSnapshotListener(FirestoreListeners.document(Restaurant.class, "config/restaurant",
                        Restaurant::new, Restaurant::new, callback));
    }

    /** Listens to config/private (Wi-Fi details and PIN setting). Staff only. */
    public static ListenerRegistration observePrivate(DataCallback<PrivateConfig> callback) {
        return FirebaseFirestore.getInstance()
                .collection("config").document("private")
                .addSnapshotListener(FirestoreListeners.document(PrivateConfig.class, "config/private",
                        PrivateConfig::new, PrivateConfig::new, callback));
    }

    /** Owner saves the restaurant settings. merge() keeps the fields we did not send. */
    public static Task<Void> saveRestaurant(Map<String, Object> fields) {
        return FirebaseFirestore.getInstance()
                .collection("config").document("restaurant")
                .set(fields, SetOptions.merge());
    }

    /** Owner saves the private settings (Wi-Fi, PIN). */
    public static Task<Void> savePrivate(Map<String, Object> fields) {
        return FirebaseFirestore.getInstance()
                .collection("config").document("private")
                .set(fields, SetOptions.merge());
    }
}
