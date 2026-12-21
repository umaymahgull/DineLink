package com.dinelink.core.bill;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Everybody pays the same; the first person also pays the few rupees that do not divide evenly. */
public final class EqualSplit implements SplitStrategy {

    @Override
    public List<Integer> split(int total, int subtotal, int count, Map<String, Integer> memberSubtotals) {
        int people = Math.max(1, count);
        int base = total / people;
        int leftover = total - base * people;
        List<Integer> shares = new ArrayList<>(people);
        shares.add(base + leftover);
        for (int i = 1; i < people; i++) {
            shares.add(base);
        }
        return shares;
    }
}
