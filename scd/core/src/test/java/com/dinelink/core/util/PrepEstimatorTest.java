package com.dinelink.core.util;

import static org.junit.Assert.assertEquals;

import com.dinelink.core.model.DishStat;
import com.dinelink.core.model.OrderItem;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Ready-time estimate (Section 10.3). */
public class PrepEstimatorTest {

    private static OrderItem item(String id) {
        OrderItem it = new OrderItem();
        it.itemId = id;
        it.qty = 1;
        return it;
    }

    @Test
    public void usesPrepMinutesWhenNoSamples() {
        Map<String, DishStat> stats = new HashMap<>();
        stats.put("naan", new DishStat("naan", 999, 0)); // zero samples -> ignored
        Map<String, Integer> prep = new HashMap<>();
        prep.put("naan", 4);
        assertEquals(240, PrepEstimator.cookTimeSeconds(Arrays.asList(item("naan")), stats, prep));
    }

    @Test
    public void usesAverageWhenSamplesExist() {
        Map<String, DishStat> stats = new HashMap<>();
        stats.put("karahi", new DishStat("karahi", 1500, 12));
        Map<String, Integer> prep = new HashMap<>();
        prep.put("karahi", 18);
        assertEquals(1500, PrepEstimator.cookTimeSeconds(Arrays.asList(item("karahi")), stats, prep));
    }

    @Test
    public void slowestDishDecides() {
        Map<String, Integer> prep = new HashMap<>();
        prep.put("naan", 4);
        prep.put("karahi", 18);
        prep.put("lassi", 3);
        List<OrderItem> items = Arrays.asList(item("naan"), item("karahi"), item("lassi"));
        assertEquals(18 * 60, PrepEstimator.cookTimeSeconds(items, null, prep));
    }

    @Test
    public void unknownDishUsesDefault() {
        assertEquals(PrepEstimator.DEFAULT_PREP_SECONDS,
                PrepEstimator.cookTimeSeconds(Arrays.asList(item("mystery")), null, null));
    }

    @Test
    public void queueDelayAddsOneCookTimePerFullBatch() {
        Map<String, Integer> prep = new HashMap<>();
        prep.put("tikka", 10);
        List<OrderItem> items = Arrays.asList(item("tikka"));
        // 2 busy tickets < 3 parallel slots -> no delay
        assertEquals(1000 + 600, PrepEstimator.estimateReadySeconds(1000, items, null, prep, 2));
        // 3 busy tickets -> one extra round
        assertEquals(1000 + 600 + 600, PrepEstimator.estimateReadySeconds(1000, items, null, prep, 3));
        // 7 busy tickets -> two extra rounds
        assertEquals(1000 + 600 + 1200, PrepEstimator.estimateReadySeconds(1000, items, null, prep, 7));
    }

    @Test
    public void runningAverage() {
        DishStat first = PrepEstimator.computeRunningAverage(null, "naan", 300);
        assertEquals(300, first.avgPrepSeconds);
        assertEquals(1, first.samples);
        DishStat second = PrepEstimator.computeRunningAverage(first, "naan", 200);
        assertEquals(250, second.avgPrepSeconds);
        assertEquals(2, second.samples);
        DishStat third = PrepEstimator.computeRunningAverage(second, "naan", 400);
        assertEquals(300, third.avgPrepSeconds);
        assertEquals(3, third.samples);
    }
}
