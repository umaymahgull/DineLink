package com.dinelink.core.model;

/** Allowed values for the "status" field. Stored in Firestore as plain strings, never Java enums. */
public final class CallStatus {
    private CallStatus() { }
    public static final String OPEN = "open";
    public static final String ACKNOWLEDGED = "acknowledged";
    public static final String RESOLVED = "resolved";
}
