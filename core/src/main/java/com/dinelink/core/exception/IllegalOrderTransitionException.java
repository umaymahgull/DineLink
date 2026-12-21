package com.dinelink.core.exception;

/**
 * Thrown when code tries to move an order to a status that is not allowed from its current status,
 * for example "served" straight from "pending", or "cooking" after the order was rejected.
 *
 * <p>It is unchecked because it signals a programming mistake (a button that should not have been
 * shown), not a problem the user can fix. Screens catch it and show a short message instead of
 * writing a wrong status to Firestore.</p>
 */
public class IllegalOrderTransitionException extends RuntimeException {

    private final String from;
    private final String to;

    /**
     * @param from the status the order has now
     * @param to   the status that was asked for
     */
    public IllegalOrderTransitionException(String from, String to) {
        super("An order cannot go from '" + from + "' to '" + to + "'");
        this.from = from;
        this.to = to;
    }

    /** @return the status the order had when the change was refused */
    public String getFrom() {
        return from;
    }

    /** @return the status that was refused */
    public String getTo() {
        return to;
    }
}
