package com.dinelink.core.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.Exclude;

import java.util.ArrayList;
import java.util.List;

/** menuItems/{itemId} - one dish. Prices are whole rupees (int). */
public class MenuItem {
    @DocumentId public String id;
    public String name;
    public String description;
    public String categoryId;
    public int price;                       // base price in PKR
    public String imageUrl;                 // https link, or a bundled drawable name like "dish_karahi"
    public List<String> allergens = new ArrayList<>();
    public int spiceLevel;                  // 0 (not spicy) .. 4
    public List<ItemSize> sizes = new ArrayList<>(); // empty = one size only
    public List<String> tags = new ArrayList<>();    // vegetarian, vegan, halal
    public String station = Station.OTHER;
    public int prepMinutes = 10;
    public boolean isAvailable = true;
    public int sortOrder;
    public String source = "manual";        // "manual" or "mealdb"
    public String mealDbId;
    public Timestamp createdAt;
    public Timestamp updatedAt;

    public MenuItem() { }

    @Exclude
    public boolean isVegetarian() {
        return tags != null && (tags.contains("vegetarian") || tags.contains("vegan"));
    }

    /** Cheapest price over all sizes (for "from Rs 950"). */
    public int minPrice() {
        int min = price;
        if (sizes != null) {
            for (ItemSize s : sizes) min = Math.min(min, price + s.priceDelta);
        }
        return min;
    }

    /** True if this dish contains any allergen in the given avoid-list. */
    public boolean containsAny(List<String> avoid) {
        if (avoid == null || allergens == null) return false;
        for (String a : allergens) if (avoid.contains(a)) return true;
        return false;
    }
}
