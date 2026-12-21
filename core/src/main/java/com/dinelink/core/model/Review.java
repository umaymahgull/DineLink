package com.dinelink.core.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;

/** reviews/{sessionId_uid} - one review per guest per visit. */
public class Review {
    @DocumentId public String id;
    public String sessionId;
    public String uid;
    public int tableNumber;
    public int rating;
    public String comment;
    public Timestamp createdAt;

    public Review() { }
}
