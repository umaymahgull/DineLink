package com.dinelink.core.model;

/** One line inside orders.items. name and unitPrice are copies taken when the order was placed. */
public class OrderItem {
    public String itemId;
    public String name;
    public int qty;
    public int unitPrice;      // already includes the size delta
    public String sizeName;
    public int spiceLevel;
    public String notes;
    public String station;

    public OrderItem() { }

    public int lineTotal() {
        return unitPrice * qty;
    }
}
