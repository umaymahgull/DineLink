package com.dinelink.core.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;

/** sessions/{sessionId}/members/{uid} - a guest who joined the table. */
public class Member {
    @DocumentId public String uid;
    public String displayName;
    public Timestamp joinedAt;

    public Member() { }
}
