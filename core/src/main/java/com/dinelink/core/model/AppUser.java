package com.dinelink.core.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.ServerTimestamp;

import java.util.ArrayList;
import java.util.List;

/** users/{uid} - one document per signed-in person (guest or staff). */
public class AppUser {
    @DocumentId public String uid;
    public String role;
    public String displayName;
    public String email;
    @ServerTimestamp public Timestamp createdAt;
    public List<String> allergenAvoid = new ArrayList<>();
    public String lastTableId;

    public AppUser() { }

    /** Two-letter initials for avatars, e.g. "Bilal Ahmed" -> "BA". */
    public String initials() {
        String n = displayName != null && !displayName.trim().isEmpty() ? displayName.trim()
                : (email != null ? email : "?");
        String[] parts = n.split("\\s+");
        String s = parts[0].substring(0, 1);
        if (parts.length > 1) s += parts[1].substring(0, 1);
        return s.toUpperCase();
    }
}
