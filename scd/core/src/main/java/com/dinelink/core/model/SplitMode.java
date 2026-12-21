package com.dinelink.core.model;

/** Allowed values for the "splitMode" field. Stored in Firestore as plain strings, never Java enums. */
public final class SplitMode {
    private SplitMode() { }
    public static final String WHOLE = "whole";
    public static final String EQUAL = "equal";
    public static final String BY_PERSON = "by_person";
}
