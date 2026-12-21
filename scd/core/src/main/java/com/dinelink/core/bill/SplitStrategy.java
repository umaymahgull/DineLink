package com.dinelink.core.bill;

import java.util.List;
import java.util.Map;

/**
 * STRATEGY pattern: one way of dividing a bill total between the people at the table.
 * The guest picks "Whole", "Equal" or "By person" on the Bill screen; each choice is one class.
 *
 * <p>Before this pattern, {@code BillCalculator.splitShares} was an if / else-if chain on the
 * split-mode string. Adding a new mode meant editing that chain; now it means adding one class.</p>
 *
 * <p><b>Postcondition for every strategy:</b> the returned shares are never empty and always add
 * up exactly to {@code total} (no rupee is lost or invented by rounding).</p>
 */
public interface SplitStrategy {

    /**
     * @param total           the bill total in whole rupees (0 or more)
     * @param subtotal        food subtotal before charges (used for "by person" proportions)
     * @param count           how many people asked for (used for "equal")
     * @param memberSubtotals each person's own food subtotal, in table order (used for "by person")
     * @return the share of each person; the first person gets any leftover rupee
     */
    List<Integer> split(int total, int subtotal, int count, Map<String, Integer> memberSubtotals);
}
