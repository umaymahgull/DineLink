package com.dinelink.core.model;

/** stats/dish_{itemId} - running average of how long a dish really takes. */
public class DishStat {
    public String itemId;
    public int avgPrepSeconds;
    public int samples;

    public DishStat() { }

    public DishStat(String itemId, int avgPrepSeconds, int samples) {
        this.itemId = itemId;
        this.avgPrepSeconds = avgPrepSeconds;
        this.samples = samples;
    }
}
