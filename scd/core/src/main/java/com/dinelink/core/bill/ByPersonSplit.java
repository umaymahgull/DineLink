package com.dinelink.core.bill;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Everybody pays for what they ordered, plus the same share of service, tax and tip.
 * The last person gets the remainder so the shares add up exactly. With no member data it
 * falls back to one share (same as {@link WholeSplit}).
 */
public final class ByPersonSplit implements SplitStrategy {

    @Override
    public List<Integer> split(int total, int subtotal, int count, Map<String, Integer> memberSubtotals) {
        if (memberSubtotals == null || memberSubtotals.isEmpty()) {
            return Collections.singletonList(total);
        }
        List<Integer> shares = new ArrayList<>(memberSubtotals.size());
        int assigned = 0;
        int remainingPeople = memberSubtotals.size();
        for (Integer own : memberSubtotals.values()) {
            remainingPeople--;
            int share = remainingPeople == 0 ? total - assigned : proportion(total, own, subtotal);
            assigned += share;
            shares.add(share);
        }
        return shares;
    }

    private static int proportion(int total, int own, int subtotal) {
        return subtotal == 0 ? 0 : (int) Math.round(total * (double) own / subtotal);
    }
}
