package com.dinelink.core.model;

/** One size option of a dish, e.g. "Half" with priceDelta -500. Stored inside menuItems.sizes. */
public class ItemSize {
    public String name;
    public int priceDelta;

    public ItemSize() { }

    public ItemSize(String name, int priceDelta) {
        this.name = name;
        this.priceDelta = priceDelta;
    }
}
