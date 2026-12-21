package com.dinelink.core.order;

import com.dinelink.core.exception.IllegalOrderTransitionException;
import com.dinelink.core.model.OrderStatus;

import java.util.HashMap;
import java.util.Map;

/**
 * Looks up the {@link OrderState} object for a status string and checks status changes.
 * This is the "context" side of the STATE pattern: callers never compare status strings
 * themselves, they ask {@code OrderLifecycle.of(order.status)}.
 */
public final class OrderLifecycle {

    private static final Map<String, OrderState> STATES = new HashMap<>();

    static {
        register(new PendingState());
        register(new AcceptedState());
        register(new CookingState());
        register(new ReadyState());
        register(new FinalState(OrderStatus.SERVED, true));
        register(new FinalState(OrderStatus.REJECTED, false));
        register(new FinalState(OrderStatus.CANCELLED, false));
    }

    /** Used for a missing or unknown status: still charged (as before), never active, no moves. */
    private static final OrderState UNKNOWN = new FinalState("unknown", true);

    private OrderLifecycle() { }

    private static void register(OrderState state) {
        STATES.put(state.status(), state);
    }

    /**
     * @param status a status string from Firestore (may be null)
     * @return the matching state object; never null
     */
    public static OrderState of(String status) {
        OrderState state = status == null ? null : STATES.get(status);
        return state == null ? UNKNOWN : state;
    }

    /**
     * Precondition check used before any status write.
     *
     * @param from the order's current status
     * @param to   the wanted status
     * @throws IllegalOrderTransitionException if the change is not in the status flow
     */
    public static void requireTransition(String from, String to) {
        if (!of(from).canMoveTo(to)) {
            throw new IllegalOrderTransitionException(from, to);
        }
    }
}
