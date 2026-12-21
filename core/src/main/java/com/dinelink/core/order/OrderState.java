package com.dinelink.core.order;

/**
 * STATE pattern: one object per order status. Each state knows which statuses may come next and
 * how an order in that state behaves (does it still count as "active"? is it charged on the bill?).
 *
 * <p>Before this pattern the same questions were answered by long {@code if} chains on the status
 * string in several classes (Order.isBillable, GuestViewModel.activeOrderCount,
 * WaiterViewModel.busyTicketsAtStations). Now every class asks the state object.</p>
 *
 * <pre>
 *   pending --accept--> accepted --start--> cooking --ready--> ready --serve--> served
 *   pending --reject--> rejected
 *   pending / accepted --cancel--> cancelled
 * </pre>
 * The same flow is enforced on the server by {@code firebase/firestore.rules}.
 */
public interface OrderState {

    /** @return the status string stored in Firestore, e.g. "cooking" */
    String status();

    /**
     * @param nextStatus the status we want to move to
     * @return true if the order may move from this state to {@code nextStatus}
     */
    boolean canMoveTo(String nextStatus);

    /** @return true while the order is still moving through the kitchen (badge on the Orders tab) */
    boolean isActive();

    /** @return true if the order is charged on the bill (rejected and cancelled orders are not) */
    boolean isBillable();

    /** @return true while the order takes up a kitchen station (accepted or cooking) */
    boolean usesKitchenStation();
}
