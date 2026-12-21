package com.dinelink.core.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.Exclude;

/** tables/{tableId} - document id like "T04". Called DiningTable because "Table" is too generic. */
public class DiningTable {
    @DocumentId public String id;
    public int number;
    public String label;
    public int seats;
    public String status = TableStatus.CLOSED;
    public String sessionId;
    public Timestamp openedAt;
    public boolean requirePin;

    public DiningTable() { }

    @Exclude
    public boolean isOpen() {
        return TableStatus.OPEN.equals(status) && sessionId != null;
    }

    /** "T4" -> table id helper: 4 -> "T04". */
    public static String idForNumber(int number) {
        return String.format(java.util.Locale.US, "T%02d", number);
    }
}
