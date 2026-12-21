package com.dinelink.staff;

import android.content.Context;

import com.dinelink.core.data.OrderRepository;
import com.dinelink.core.model.Order;
import com.dinelink.core.model.OrderStatus;
import com.dinelink.core.util.NotificationHelper;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Tells the waiter (and the owner) with a phone notification when the kitchen marks food READY.
 *
 * It listens to the kitchen orders in Firestore for as long as a waiter/owner is signed in,
 * even when the waiter screen itself is not open (for example while the owner looks at the
 * kitchen board on the same phone). Started by StaffLaunchActivity, stopped on sign out.
 */
public final class ReadyOrderNotifier {
    private ReadyOrderNotifier() { }

    private static ListenerRegistration listener;
    private static final Set<String> alreadyNotified = new HashSet<>();
    private static boolean firstLoad = true;

    /** Starts listening (does nothing if it is already running). */
    public static void start(Context context) {
        if (listener != null) return;
        Context appContext = context.getApplicationContext();
        firstLoad = true;
        listener = OrderRepository.observeKitchenOrders(orders -> onOrders(appContext, orders));
    }

    /** Called every time the accepted / cooking / ready orders change. */
    private static void onOrders(Context context, List<Order> orders) {
        for (Order order : orders) {
            if (!OrderStatus.READY.equals(order.status)) continue;
            boolean isNew = alreadyNotified.add(order.id);
            // On the first load we only remember what is already ready (no flood of old alerts)
            if (isNew && !firstLoad) {
                NotificationHelper.readyToServe(context, order.ticket(), order.tableNumber);
            }
        }
        firstLoad = false;
    }

    /** Stops listening (on sign out). */
    public static void stop() {
        if (listener != null) listener.remove();
        listener = null;
        alreadyNotified.clear();
    }
}
