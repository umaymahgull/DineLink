package com.dinelink.core.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;

/** serviceCalls/{sessionId_type} - "call the waiter" for water, the bill or help. */
public class ServiceCall {
    @DocumentId public String id;
    public String tableId;
    public int tableNumber;
    public String sessionId;
    public String type;
    public String status;
    public Timestamp createdAt;
    public Timestamp updatedAt;
    public String acknowledgedBy;

    public ServiceCall() { }

    public static String idFor(String sessionId, String type) {
        return sessionId + "_" + type;
    }
}
