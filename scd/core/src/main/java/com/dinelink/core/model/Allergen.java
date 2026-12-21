package com.dinelink.core.model;

import java.util.Arrays;
import java.util.List;

/** Allowed values for the "allergens" field. Stored in Firestore as plain strings, never Java enums. */
public final class Allergen {
    private Allergen() { }
    public static final String DAIRY = "dairy";
    public static final String NUTS = "nuts";
    public static final String GLUTEN = "gluten";
    public static final String EGG = "egg";
    public static final String SOY = "soy";
    public static final String SEAFOOD = "seafood";
    public static final String SESAME = "sesame";

    /** Every value, in the order screens show them. */
    public static final List<String> ALL = Arrays.asList(DAIRY, NUTS, GLUTEN, EGG, SOY, SEAFOOD, SESAME);
}
