package com.dinelink.core.exception;

/**
 * Thrown by {@link com.dinelink.core.order.OrderBuilder} when a cart cannot be sent as an order:
 * the cart is empty, it has too many lines, or a dish / deal is no longer available.
 *
 * <p>It is a checked exception because the guest can fix it (remove a dish, wait, ask the waiter).
 * The message is written for the guest and is shown on screen as it is.</p>
 */
public class OrderValidationException extends Exception {

    /** @param userMessage a sentence the guest can read, e.g. "Your cart is empty." */
    public OrderValidationException(String userMessage) {
        super(userMessage);
    }
}
