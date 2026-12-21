package com.dinelink.core.model;

import java.util.Arrays;
import java.util.List;

/** Allowed values for the "station" field. Stored in Firestore as plain strings, never Java enums. */
public final class Station {
    private Station() { }
    public static final String GRILL = "grill";
    public static final String TANDOOR = "tandoor";
    public static final String FRYER = "fryer";
    public static final String COLD = "cold";
    public static final String OTHER = "other";

    /** Every value, in the order screens show them. */
    public static final List<String> ALL = Arrays.asList(GRILL, TANDOOR, FRYER, COLD, OTHER);
}
