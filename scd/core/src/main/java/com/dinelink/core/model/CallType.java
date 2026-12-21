package com.dinelink.core.model;

/** Allowed values for the "type" field. Stored in Firestore as plain strings, never Java enums. */
public final class CallType {
    private CallType() { }
    public static final String WATER = "water";
    public static final String BILL = "bill";
    public static final String HELP = "help";
}
