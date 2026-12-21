package com.dinelink.core.util;

import com.dinelink.core.model.DishStat;
import com.dinelink.core.model.Order;
import com.dinelink.core.model.OrderItem;
import com.google.firebase.Timestamp;

import java.util.List;
import java.util.Map;

/**
 * "Ready in about N min" (Section 10.2). A simple formula over Firestore data.
 *
 *   cookTime   = slowest dish in the order (dishes cook in parallel)
 *   queueDelay = (activeTicketsAtStation / KITCHEN_PARALLELISM) * cookTime
 *   readyAt    = acceptedAt + cookTime + queueDelay
 */
public final class PrepEstimator {
    private PrepEstimator() { }

    /** How many tickets one station can cook at the same time. */
    public static final int KITCHEN_PARALLELISM = 3;
    /** Used when a dish has no stats and no prepMinutes. */
    public static final int DEFAULT_PREP_SECONDS = 10 * 60;

    public static Timestamp estimateReadyAt(Order order, Map<String, DishStat> stats,
                                            Map<String, Integer> prepMinutesByItem,
                                            int activeTicketsAtStation) {
        long acceptedSeconds = order.acceptedAt != null
                ? order.acceptedAt.getSeconds()
                : System.currentTimeMillis() / 1000;
        long ready = estimateReadySeconds(acceptedSeconds, order.items, stats,
                prepMinutesByItem, activeTicketsAtStation);
        return new Timestamp(ready, 0);
    }

    /** Pure maths version, used by the unit tests. */
    public static long estimateReadySeconds(long acceptedAtSeconds, List<OrderItem> items,
                                            Map<String, DishStat> stats,
                                            Map<String, Integer> prepMinutesByItem,
                                            int activeTicketsAtStation) {
        long cookTime = cookTimeSeconds(items, stats, prepMinutesByItem);
        long queueDelay = (long) (activeTicketsAtStation / KITCHEN_PARALLELISM) * cookTime;
        return acceptedAtSeconds + cookTime + queueDelay;
    }

    /** The slowest dish decides (max, not sum). */
    public static long cookTimeSeconds(List<OrderItem> items, Map<String, DishStat> stats,
                                       Map<String, Integer> prepMinutesByItem) {
        long max = 0;
        if (items == null) return DEFAULT_PREP_SECONDS;
        for (OrderItem it : items) {
            max = Math.max(max, dishSeconds(it.itemId, stats, prepMinutesByItem));
        }
        return max == 0 ? DEFAULT_PREP_SECONDS : max;
    }

    static long dishSeconds(String itemId, Map<String, DishStat> stats,
                            Map<String, Integer> prepMinutesByItem) {
        DishStat s = stats == null ? null : stats.get(itemId);
        if (s != null && s.samples > 0) return s.avgPrepSeconds;
        Integer m = prepMinutesByItem == null ? null : prepMinutesByItem.get(itemId);
        return m != null && m > 0 ? m * 60L : DEFAULT_PREP_SECONDS;
    }

    /**
     * newAvg = (avg * samples + actual) / (samples + 1); samples + 1 (Section 10.3).
     *
     * <p><b>Precondition:</b> {@code actualSeconds > 0} (a dish cannot take zero or negative time).<br>
     * <b>Postconditions:</b> {@code samples} goes up by exactly one, and the new average lies between
     * the old average and {@code actualSeconds}.</p>
     *
     * @param existing      the dish's current statistics, or null for its first sample
     * @param itemId        the dish id
     * @param actualSeconds how long this ticket really took
     * @return new statistics (the old object is not changed)
     * @throws IllegalArgumentException if {@code actualSeconds <= 0}
     */
    public static DishStat computeRunningAverage(DishStat existing, String itemId, long actualSeconds) {
        if (actualSeconds <= 0) {
            throw new IllegalArgumentException("actualSeconds must be positive, was " + actualSeconds);
        }
        if (existing == null || existing.samples <= 0) {
            return new DishStat(itemId, (int) actualSeconds, 1);
        }
        long total = (long) existing.avgPrepSeconds * existing.samples + actualSeconds;
        int samples = existing.samples + 1;
        DishStat updated = new DishStat(itemId, (int) Math.round(total / (double) samples), samples);

        long low = Math.min(existing.avgPrepSeconds, actualSeconds);
        long high = Math.max(existing.avgPrepSeconds, actualSeconds);
        Contract.ensure(updated.samples == samples, "one more sample");
        Contract.ensure(updated.avgPrepSeconds >= low && updated.avgPrepSeconds <= high,
                "new average lies between the old average and the new time");
        return updated;
    }
}
