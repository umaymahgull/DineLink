package com.dinelink.core.model;

/** Allowed values for the "role" field. Stored in Firestore as plain strings, never Java enums. */
public final class Role {
    private Role() { }
    public static final String GUEST = "guest";
    public static final String CUSTOMER = "customer";
    public static final String PENDING = "pending";
    public static final String WAITER = "waiter";
    public static final String KITCHEN = "kitchen";
    public static final String OWNER = "owner";
}
