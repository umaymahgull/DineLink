package com.dinelink.core.data;

import com.dinelink.core.model.Order;
import com.dinelink.core.model.OrderStatus;
import com.google.android.gms.tasks.Task;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Everything about the "orders" collection: placing an order and changing its status.
 *
 * Status flow of one order:
 *   pending -> accepted (waiter) -> cooking (kitchen) -> ready (kitchen) -> served (waiter)
 *   pending -> rejected (waiter)       pending/accepted -> cancelled
 *
 * Lists are sorted here on the phone, so Firestore needs no extra index.
 */
public class OrderRepository {

    /** Most orders shown in a guest's order history. */
    public static final int HISTORY_LIMIT = 50;

    /** Guest places an order. Firestore creates a new document with an automatic id. */
    public static Task<Void> placeOrder(Map<String, Object> order) {
        order.put("status", OrderStatus.PENDING);
        order.put("createdAt", FieldValue.serverTimestamp());
        return FirebaseFirestore.getInstance().collection("orders").document().set(order);
    }

    // ---------------- listening to lists of orders ----------------

    /** Every order of one table visit (guest Orders/Bill screens, waiter table sheet). Newest first. */
    public static ListenerRegistration observeSessionOrders(String sessionId, DataCallback<List<Order>> callback) {
        Query query = FirebaseFirestore.getInstance().collection("orders").whereEqualTo("sessionId", sessionId);
        return listenToOrders(query, true, callback);
    }

    /** Waiter queue: every order still waiting to be accepted. Oldest first. */
    public static ListenerRegistration observePendingOrders(DataCallback<List<Order>> callback) {
        Query query = FirebaseFirestore.getInstance().collection("orders").whereEqualTo("status", OrderStatus.PENDING);
        return listenToOrders(query, false, callback);
    }

    /** Kitchen board: accepted, cooking and ready orders. Oldest first. */
    public static ListenerRegistration observeKitchenOrders(DataCallback<List<Order>> callback) {
        Query query = FirebaseFirestore.getInstance().collection("orders")
                .whereIn("status", Arrays.asList(OrderStatus.ACCEPTED, OrderStatus.COOKING, OrderStatus.READY));
        return listenToOrders(query, false, callback);
    }

    /** Guest order history: the orders I placed. Newest first, at most 50. */
    public static ListenerRegistration observeMyOrders(String uid, DataCallback<List<Order>> callback) {
        Query query = FirebaseFirestore.getInstance().collection("orders").whereEqualTo("placedByUid", uid);
        return listenToOrders(query, true, orders ->
                callback.onData(orders.size() > HISTORY_LIMIT ? orders.subList(0, HISTORY_LIMIT) : orders));
    }

    /** Owner dashboard: every order created since a date (for example the start of today). */
    public static ListenerRegistration observeOrdersSince(Date since, DataCallback<List<Order>> callback) {
        Query query = FirebaseFirestore.getInstance().collection("orders")
                .whereGreaterThanOrEqualTo("createdAt", new Timestamp(since));
        return listenToOrders(query, false, callback);
    }

    /** Starts a live listener on a query of orders, converts the documents to Order objects and sorts them. */
    private static ListenerRegistration listenToOrders(Query query, boolean newestFirst, DataCallback<List<Order>> callback) {
        Comparator<Order> oldestFirst = Comparator.comparingLong(Order::createdMillis);
        return query.addSnapshotListener(FirestoreListeners.list(Order.class, "orders",
                newestFirst ? oldestFirst.reversed() : oldestFirst, null, callback));
    }

    // ---------------- status changes (each one is allowed by a rule in firestore.rules) ----------------

    /** Waiter accepts an order and saves when it should be ready. */
    public static Task<Void> accept(String orderId, String waiterUid, Timestamp estimatedReadyAt) {
        Map<String, Object> changes = new HashMap<>();
        changes.put("status", OrderStatus.ACCEPTED);
        changes.put("acceptedAt", FieldValue.serverTimestamp());
        changes.put("acceptedBy", waiterUid);
        changes.put("estimatedReadyAt", estimatedReadyAt);
        return FirebaseFirestore.getInstance().collection("orders").document(orderId).update(changes);
    }

    /** Waiter rejects an order. */
    public static Task<Void> reject(String orderId) {
        return FirebaseFirestore.getInstance().collection("orders").document(orderId)
                .update("status", OrderStatus.REJECTED);
    }

    /** Waiter brought the food to the table. */
    public static Task<Void> markServed(String orderId) {
        Map<String, Object> changes = new HashMap<>();
        changes.put("status", OrderStatus.SERVED);
        changes.put("servedAt", FieldValue.serverTimestamp());
        return FirebaseFirestore.getInstance().collection("orders").document(orderId).update(changes);
    }

    /** Guest (while pending) or waiter (while pending/accepted) cancels an order. */
    public static Task<Void> cancel(String orderId) {
        return FirebaseFirestore.getInstance().collection("orders").document(orderId)
                .update("status", OrderStatus.CANCELLED);
    }
}
