package com.dinelink.core.util;

import static org.junit.Assert.assertEquals;

import com.dinelink.core.model.Bill;
import com.dinelink.core.model.DishStat;
import com.dinelink.core.model.Order;
import com.dinelink.core.model.OrderStatus;
import com.dinelink.core.model.SplitMode;

import org.junit.Test;

import java.util.Collections;
import java.util.List;

/**
 * Preconditions and postconditions of the specified methods (docs/specifications.md).
 * Gradle runs unit tests with assertions on (-ea), so the assert-based postconditions are checked too.
 */
public class SpecificationTest {

    private static List<Order> oneOrder(int subtotal) {
        Order o = new Order();
        o.subtotal = subtotal;
        o.status = OrderStatus.SERVED;
        return Collections.singletonList(o);
    }

    @Test(expected = IllegalArgumentException.class)
    public void computeBill_nullOrders_throws() {
        BillCalculator.computeBill(null, null, 0, SplitMode.WHOLE, 1, null);
    }

    @Test(expected = IllegalArgumentException.class)
    public void computeBill_negativeTipPercent_throws() {
        BillCalculator.computeBill(oneOrder(100), null, -1, SplitMode.WHOLE, 1, null);
    }

    @Test(expected = IllegalArgumentException.class)
    public void computeBill_customTipBelowMinusOne_throws() {
        BillCalculator.computeBill(oneOrder(100), null, 0, -2, SplitMode.WHOLE, 1, null);
    }

    @Test
    public void computeBill_boundaryValues_accepted() {
        Bill b = BillCalculator.computeBill(oneOrder(1000), null, 0, BillCalculator.NO_CUSTOM_TIP, SplitMode.EQUAL, 3, null);
        assertEquals(1000, b.total);
        Bill custom = BillCalculator.computeBill(oneOrder(1000), null, 10, 0, SplitMode.WHOLE, 1, null);
        assertEquals(0, custom.tipAmount);   // custom tip of exactly 0 wins over 10 %
        assertEquals(0, custom.tipPercent);
    }

    @Test
    public void computeBill_postcondition_totalIsSumOfParts() {
        Bill b = BillCalculator.computeBill(oneOrder(4230), null, 10, SplitMode.EQUAL, 3, null);
        assertEquals(b.subtotal + b.serviceCharge + b.tax + b.tipAmount, b.total);
        assertEquals(b.total, b.shares.stream().mapToInt(Integer::intValue).sum());
        assertEquals(3, b.splitCount);
    }

    @Test(expected = IllegalArgumentException.class)
    public void runningAverage_zeroSeconds_throws() {
        PrepEstimator.computeRunningAverage(null, "naan", 0);
    }

    @Test(expected = IllegalArgumentException.class)
    public void runningAverage_negativeSeconds_throws() {
        PrepEstimator.computeRunningAverage(new DishStat("naan", 300, 2), "naan", -5);
    }

    @Test
    public void runningAverage_oneSecond_boundaryAccepted() {
        DishStat s = PrepEstimator.computeRunningAverage(null, "naan", 1);
        assertEquals(1, s.avgPrepSeconds);
        assertEquals(1, s.samples);
    }

    @Test
    public void runningAverage_postcondition_oneMoreSampleAndBetweenValues() {
        DishStat old = new DishStat("tikka", 600, 4);
        DishStat updated = PrepEstimator.computeRunningAverage(old, "tikka", 900);
        assertEquals(5, updated.samples);
        assertEquals(660, updated.avgPrepSeconds);
        assertEquals(600, old.avgPrepSeconds); // the old object is not changed
    }
}
