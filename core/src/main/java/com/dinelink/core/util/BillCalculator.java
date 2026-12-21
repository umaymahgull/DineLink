package com.dinelink.core.util;

import com.dinelink.core.bill.SplitStrategies;
import com.dinelink.core.model.Bill;
import com.dinelink.core.model.Order;
import com.dinelink.core.model.Restaurant;
import com.dinelink.core.model.SplitMode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Works out the bill (Section 10.1). Plain Java, so it is easy to unit-test.
 *
 * <pre>
 *   serviceCharge = subtotal * service%
 *   tax           = (subtotal + serviceCharge) * tax%
 *   tip           = subtotal * tip%   (or a custom amount)
 *   total         = subtotal + serviceCharge + tax + tip
 * </pre>
 *
 * <p>The split between people is delegated to a {@link com.dinelink.core.bill.SplitStrategy}.</p>
 */
public final class BillCalculator {

    /** Passed as {@code customTipAmount} to mean "use the tip percentage instead". */
    public static final int NO_CUSTOM_TIP = -1;
    private static final double PERCENT = 100.0;

    private BillCalculator() { }

    /**
     * Same as the spec's signature: tip given as a percentage.
     *
     * @see #computeBill(List, Restaurant, int, int, String, int, Map)
     */
    public static Bill computeBill(List<Order> orders, Restaurant config, int tipPercent,
                                   String splitMode, int splitCount,
                                   Map<String, Integer> memberSubtotals) {
        return computeBill(orders, config, tipPercent, NO_CUSTOM_TIP, splitMode, splitCount, memberSubtotals);
    }

    /**
     * Builds the bill for a table visit.
     *
     * <p><b>Preconditions:</b> {@code orders != null}, {@code tipPercent >= 0},
     * {@code customTipAmount >= -1}.<br>
     * <b>Postconditions:</b> {@code total == subtotal + serviceCharge + tax + tipAmount};
     * the shares add up to {@code total}; every amount is 0 or more.</p>
     *
     * @param orders          every order of the visit (rejected / cancelled ones are skipped)
     * @param config          restaurant settings (tax and service %); null means 0 %
     * @param tipPercent      tip as a percentage of the subtotal
     * @param customTipAmount a fixed tip in rupees, or {@link #NO_CUSTOM_TIP} to use tipPercent
     * @param splitMode       one of the {@link SplitMode} values
     * @param splitCount      number of people for an equal split
     * @param memberSubtotals each person's own subtotal for a by-person split (may be null)
     * @return the filled-in bill (not yet saved)
     * @throws IllegalArgumentException if a precondition is broken
     */
    public static Bill computeBill(List<Order> orders, Restaurant config, int tipPercent,
                                   int customTipAmount, String splitMode, int splitCount,
                                   Map<String, Integer> memberSubtotals) {
        // preconditions
        if (orders == null) throw new IllegalArgumentException("orders must not be null");
        if (tipPercent < 0) throw new IllegalArgumentException("tipPercent must be 0 or more");
        if (customTipAmount < NO_CUSTOM_TIP) throw new IllegalArgumentException("customTipAmount must be -1 or more");

        Bill bill = new Bill();
        bill.subtotal = billableSubtotal(orders);
        bill.serviceCharge = percentOf(bill.subtotal, config == null ? 0 : config.serviceChargePercent);
        bill.tax = percentOf(bill.subtotal + bill.serviceCharge, config == null ? 0 : config.taxPercent);
        boolean customTip = customTipAmount >= 0;
        bill.tipPercent = customTip ? 0 : tipPercent;
        bill.tipAmount = customTip ? customTipAmount : percentOf(bill.subtotal, tipPercent);
        bill.total = bill.subtotal + bill.serviceCharge + bill.tax + bill.tipAmount;

        applySplit(bill, splitMode, splitCount, memberSubtotals);

        // postconditions and invariant
        Contract.ensure(bill.total == bill.subtotal + bill.serviceCharge + bill.tax + bill.tipAmount,
                "total = subtotal + service + tax + tip");
        Contract.ensure(sum(bill.shares) == bill.total, "shares add up to the total");
        return bill;
    }

    /** Subtotal of every order that is still charged (not rejected or cancelled). */
    private static int billableSubtotal(List<Order> orders) {
        return orders.stream().filter(Order::isBillable).mapToInt(o -> o.subtotal).sum();
    }

    private static int percentOf(int amount, int percent) {
        return (int) Math.round(amount * percent / PERCENT);
    }

    /** Fills splitMode, splitCount and the display-only shares (one payment is still recorded). */
    private static void applySplit(Bill bill, String splitMode, int splitCount, Map<String, Integer> memberSubtotals) {
        bill.splitMode = splitMode == null ? SplitMode.WHOLE : splitMode;
        bill.shares = splitShares(bill.total, bill.subtotal, bill.splitMode, splitCount, memberSubtotals);
        if (SplitMode.WHOLE.equals(bill.splitMode)) {
            bill.splitCount = 1;
        } else if (SplitMode.BY_PERSON.equals(bill.splitMode)) {
            bill.splitCount = Math.max(1, bill.shares.size());
        } else {
            bill.splitCount = Math.max(1, splitCount);
        }
    }

    /**
     * Divides the total between people. Shares always add up exactly to total.
     *
     * @return a new, modifiable list of shares
     */
    public static List<Integer> splitShares(int total, int subtotal, String mode, int count,
                                            Map<String, Integer> memberSubtotals) {
        List<Integer> shares = new ArrayList<>(
                SplitStrategies.forMode(mode).split(total, subtotal, count, memberSubtotals));
        Contract.ensure(!shares.isEmpty() && sum(shares) == total, "split shares add up to the total");
        return shares;
    }

    private static int sum(List<Integer> values) {
        return values.stream().mapToInt(Integer::intValue).sum();
    }
}
