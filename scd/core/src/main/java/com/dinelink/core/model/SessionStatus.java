package com.dinelink.core.model;

/** Allowed values for the "status" field. Stored in Firestore as plain strings, never Java enums. */
public final class SessionStatus {
    private SessionStatus() { }
    public static final String ACTIVE = "active";
    public static final String BILLING = "billing";
    public static final String CLOSED = "closed";
}
