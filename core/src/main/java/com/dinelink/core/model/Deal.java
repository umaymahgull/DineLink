package com.dinelink.core.model;

import com.google.firebase.firestore.DocumentId;

import java.util.ArrayList;
import java.util.List;

/** deals/{dealId} - a combo at a fixed price (F-21, optional). */
public class Deal {
    @DocumentId public String id;
    public String title;
    public String description;
    public List<DealItem> items = new ArrayList<>();
    public int dealPrice;
    public String imageUrl;
    public boolean isActive = true;

    public Deal() { }
}
