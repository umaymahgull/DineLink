package com.dinelink.core.model;

/** Allowed values for the "status" field. Stored in Firestore as plain strings, never Java enums. */
public final class TableStatus {
    private TableStatus() { }
    public static final String CLOSED = "closed";
    public static final String OPEN = "open";
    public static final String BILLING = "billing";
}
