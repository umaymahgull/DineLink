package com.dinelink.core.model;

/** One dish inside a deal. */
public class DealItem {
    public String itemId;
    public int qty;

    public DealItem() { }

    public DealItem(String itemId, int qty) {
        this.itemId = itemId;
        this.qty = qty;
    }
}
