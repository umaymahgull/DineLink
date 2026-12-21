package com.dinelink.core.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * config/restaurant - readable by any signed-in user.
 * Firestore fills these public fields automatically (field name = Firestore key).
 */
public class Restaurant {
    public String name = "DineLink";
    public String address;               // shown on the receipt (optional)
    public String currency = "PKR";
    public int taxPercent;
    public int serviceChargePercent;
    public List<Integer> tipOptions = new ArrayList<>(Arrays.asList(0, 5, 10, 15));
    public String bankDetails;

    public Restaurant() { } // Firestore needs an empty constructor
}
