package com.dinelink.core.data;

import com.dinelink.core.model.DishStat;
import com.dinelink.core.model.Order;
import com.dinelink.core.model.OrderItem;
import com.dinelink.core.model.OrderStatus;
import com.dinelink.core.util.PrepEstimator;
import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Source;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Kitchen actions on "orders" and the cooking-time statistics in "stats".
 *   stats/dish_{itemId} -> average real cooking time of a dish (used for "Ready in about N min")
 */
public class KitchenRepository {

    /** Cook taps "Start": order status becomes "cooking". */
    public static Task<Void> startCooking(String orderId) {
        Map<String, Object> changes = new HashMap<>();
        changes.put("status", OrderStatus.COOKING);
        changes.put("cookingAt", FieldValue.serverTimestamp());
        return FirebaseFirestore.getInstance().collection("orders").document(orderId).update(changes);
    }

    /**
     * Cook taps "Ready": order status becomes "ready".
     * After that we read the order back and update the average cooking time of each dish on it.
     */
    public static Task<Void> markReady(String orderId) {
        DocumentReference orderDoc = FirebaseFirestore.getInstance().collection("orders").document(orderId);

        Map<String, Object> changes = new HashMap<>();
        changes.put("status", OrderStatus.READY);
        changes.put("readyAt", FieldValue.serverTimestamp());
        Task<Void> updateTask = orderDoc.update(changes);

        // When the update worked, read the order from the server (so readyAt is the real server time)
        updateTask.addOnSuccessListener(unused ->
                orderDoc.get(Source.SERVER).addOnSuccessListener(KitchenRepository::updateStats));
        return updateTask;
    }

    /** Works out how long the order took and updates the stats of every dish on it. */
    private static void updateStats(DocumentSnapshot orderSnapshot) {
        Order order = orderSnapshot.toObject(Order.class);
        if (order == null || order.acceptedAt == null || order.readyAt == null) return;

        long secondsTaken = order.readyAt.getSeconds() - order.acceptedAt.getSeconds();
        if (secondsTaken <= 0) return;

        Set<String> alreadyDone = new HashSet<>(); // a dish twice on one ticket counts once
        for (OrderItem item : order.items) {
            if (item.itemId == null || alreadyDone.contains(item.itemId)) continue;
            alreadyDone.add(item.itemId);
            updateDishStat(item.itemId, secondsTaken);
        }
    }

    /**
     * Updates stats/dish_{itemId} with the new running average.
     * A transaction is used so two cooks finishing at the same moment cannot overwrite each other.
     */
    private static void updateDishStat(String itemId, long secondsTaken) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        DocumentReference statDoc = db.collection("stats").document("dish_" + itemId);

        db.runTransaction(transaction -> {
            DocumentSnapshot current = transaction.get(statDoc);
            DishStat old = current.exists() ? current.toObject(DishStat.class) : null;
            DishStat updated = PrepEstimator.computeRunningAverage(old, itemId, secondsTaken);

            Map<String, Object> data = new HashMap<>();
            data.put("itemId", itemId);
            data.put("avgPrepSeconds", updated.avgPrepSeconds);
            data.put("samples", updated.samples);
            transaction.set(statDoc, data);
            return null;
        });
    }

    /** Listens to all dish statistics. Gives back a map: dish id -> its stats. */
    public static ListenerRegistration observeStats(DataCallback<Map<String, DishStat>> callback) {
        return FirebaseFirestore.getInstance()
                .collection("stats")
                .addSnapshotListener(FirestoreListeners.query("stats",
                        snapshot -> snapshot.toObjects(DishStat.class).stream()
                                .filter(stat -> stat.itemId != null)
                                .collect(Collectors.toMap(stat -> stat.itemId, stat -> stat, (a, b) -> b)),
                        null, callback));
    }
}
