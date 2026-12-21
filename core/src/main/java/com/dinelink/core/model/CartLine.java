package com.dinelink.core.model;

import java.util.Objects;

/**
 * One line in the guest's cart (kept on the phone only, saved as JSON in SharedPreferences).
 * It becomes an {@link OrderItem} when the order is placed.
 */
public class CartLine {
    public String itemId;
    public String name;
    public int unitPrice;    // includes size delta
    public int qty = 1;
    public String sizeName;
    public int spiceLevel;
    public String notes;
    public String station;
    public String imageUrl;
    public String source = "manual"; // how the line was added (always "manual")

    public CartLine() { }

    /** @return price of this line: unit price times quantity */
    public int lineTotal() {
        return unitPrice * qty;
    }

    /** @return true if {@code other} is the same dish, size and note (so the two lines can merge) */
    public boolean sameChoiceAs(CartLine other) {
        return Objects.equals(itemId, other.itemId) && Objects.equals(sizeName, other.sizeName)
                && Objects.equals(notes, other.notes);
    }
}
