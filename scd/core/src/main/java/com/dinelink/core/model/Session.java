package com.dinelink.core.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;

import java.util.Map;

/** sessions/{sessionId} - one seating at one table, from "Open table" until paid/closed. */
public class Session {
    @DocumentId public String id;
    public String tableId;
    public int tableNumber;
    public String status = SessionStatus.ACTIVE;
    public String openedBy;
    public String openedByName;
    public Timestamp openedAt;
    public Timestamp closedAt;
    public boolean requirePin;
    public Map<String, String> wifi;   // {ssid, password}
    public int seats;
    public String closeReason;

    public Session() { }
}
