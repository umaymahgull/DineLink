package com.dinelink.core.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.Exclude;

import java.util.ArrayList;
import java.util.List;

/** bills/{sessionId} - the single payable total for a session. All amounts are whole PKR. */
public class Bill {
    @DocumentId public String id;      // same as the session id
    public String sessionId;
    public String tableId;
    public int subtotal;
    public int serviceCharge;
    public int tax;
    public int tipPercent;
    public int tipAmount;
    public int total;
    public String splitMode = SplitMode.WHOLE;
    public int splitCount = 1;
    public String status = BillStatus.OPEN;
    public String paymentMethod;
    public String paymentReference;
    public String requestedBy;
    public Timestamp requestedAt;
    public Timestamp paidAt;
    public String confirmedBy;

    /** Per-person shares for display only (never stored in Firestore). */
    @Exclude public List<Integer> shares = new ArrayList<>();

    public Bill() { }
}
