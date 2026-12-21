package com.dinelink.core.model;

/** Allowed values for the "status" field. Stored in Firestore as plain strings, never Java enums. */
public final class OrderStatus {
    private OrderStatus() { }
    public static final String PENDING = "pending";
    public static final String ACCEPTED = "accepted";
    public static final String REJECTED = "rejected";
    public static final String COOKING = "cooking";
    public static final String READY = "ready";
    public static final String SERVED = "served";
    public static final String CANCELLED = "cancelled";
}
