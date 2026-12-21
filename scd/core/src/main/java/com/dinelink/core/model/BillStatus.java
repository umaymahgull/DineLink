package com.dinelink.core.model;

/** Allowed values for the "status" field. Stored in Firestore as plain strings, never Java enums. */
public final class BillStatus {
    private BillStatus() { }
    public static final String OPEN = "open";
    public static final String PAYMENT_REQUESTED = "payment_requested";
    public static final String PAID = "paid";
}
