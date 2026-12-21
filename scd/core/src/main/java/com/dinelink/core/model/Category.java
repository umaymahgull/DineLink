package com.dinelink.core.model;

import com.google.firebase.firestore.DocumentId;

/** categories/{categoryId} */
public class Category {
    @DocumentId public String id;
    public String name;
    public int sortOrder;
    public boolean isActive = true;

    public Category() { }
}
