package com.dinelink.core.bill;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/** One person pays everything. */
public final class WholeSplit implements SplitStrategy {

    @Override
    public List<Integer> split(int total, int subtotal, int count, Map<String, Integer> memberSubtotals) {
        return Collections.singletonList(total);
    }
}
