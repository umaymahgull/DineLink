package com.dinelink.core.util;

import static org.junit.Assert.assertEquals;

import com.dinelink.core.model.Bill;
import com.dinelink.core.model.Order;
import com.dinelink.core.model.OrderStatus;
import com.dinelink.core.model.Restaurant;
import com.dinelink.core.model.SplitMode;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Bill maths (Section 10.1). Run: right-click this file > Run 'BillCalculatorTest'. */
public class BillCalculatorTest {

    private static Order order(int subtotal, String status) {
        Order o = new Order();
        o.subtotal = subtotal;
        o.status = status;
        return o;
    }

    private static Restaurant dera() {
        Restaurant r = new Restaurant();
        r.serviceChargePercent = 10;
        r.taxPercent = 5;
        return r;
    }

    private static int sum(List<Integer> list) {
        int s = 0;
        for (int v : list) s += v;
        return s;
    }

    /** The exact numbers from the mockup: 4,230 + 423 + 233 + 423 = 5,309. */
    @Test
    public void mockupExample() {
        List<Order> orders = Arrays.asList(order(1690, OrderStatus.SERVED),
                order(1500, OrderStatus.READY), order(1040, OrderStatus.PENDING));
        Bill b = BillCalculator.computeBill(orders, dera(), 10, SplitMode.WHOLE, 1, null);
        assertEquals(4230, b.subtotal);
        assertEquals(423, b.serviceCharge);
        assertEquals(233, b.tax);
        assertEquals(423, b.tipAmount);
        assertEquals(5309, b.total);
        assertEquals(1, b.shares.size());
        assertEquals(5309, (int) b.shares.get(0));
    }

    @Test
    public void rejectedAndCancelledOrdersAreNotCharged() {
        List<Order> orders = Arrays.asList(order(1000, OrderStatus.SERVED),
                order(500, OrderStatus.REJECTED), order(700, OrderStatus.CANCELLED));
        Bill b = BillCalculator.computeBill(orders, dera(), 0, SplitMode.WHOLE, 1, null);
        assertEquals(1000, b.subtotal);
        assertEquals(100, b.serviceCharge);
        assertEquals(55, b.tax);
        assertEquals(1155, b.total);
    }

    @Test
    public void emptyBillIsZero() {
        Bill b = BillCalculator.computeBill(new ArrayList<>(), dera(), 15, SplitMode.EQUAL, 3, null);
        assertEquals(0, b.total);
        assertEquals(3, b.shares.size());
        assertEquals(0, sum(b.shares));
    }

    @Test
    public void customTipReplacesPercentage() {
        Bill b = BillCalculator.computeBill(Arrays.asList(order(1000, OrderStatus.SERVED)),
                dera(), 10, 250, SplitMode.WHOLE, 1, null);
        assertEquals(250, b.tipAmount);
        assertEquals(0, b.tipPercent);
        assertEquals(1000 + 100 + 55 + 250, b.total);
    }

    @Test
    public void equalSplitPutsLeftoverOnFirstShare() {
        List<Integer> shares = BillCalculator.splitShares(1000, 800, SplitMode.EQUAL, 3, null);
        assertEquals(Arrays.asList(334, 333, 333), shares);
        assertEquals(1000, sum(shares));
    }

    @Test
    public void byPersonSharesAddUpToTotal() {
        Map<String, Integer> own = new LinkedHashMap<>();
        own.put("hamza", 2350);   // karahi + naan + lassi + fries
        own.put("ayesha", 1880);
        List<Integer> shares = BillCalculator.splitShares(5309, 4230, SplitMode.BY_PERSON, 2, own);
        assertEquals(2, shares.size());
        assertEquals(5309, sum(shares));
        assertEquals(Math.round(5309 * 2350 / 4230.0), (long) shares.get(0));
    }

    @Test
    public void byPersonWithThreePeopleAndRounding() {
        Map<String, Integer> own = new LinkedHashMap<>();
        own.put("a", 333);
        own.put("b", 333);
        own.put("c", 334);
        List<Integer> shares = BillCalculator.splitShares(1157, 1000, SplitMode.BY_PERSON, 3, own);
        assertEquals(1157, sum(shares));
    }

    @Test
    public void byPersonWithoutMembersFallsBackToOneShare() {
        List<Integer> shares = BillCalculator.splitShares(900, 800, SplitMode.BY_PERSON, 2, null);
        assertEquals(Arrays.asList(900), shares);
    }

    @Test
    public void wholeAlwaysHasSplitCountOne() {
        Bill b = BillCalculator.computeBill(Arrays.asList(order(500, OrderStatus.SERVED)),
                dera(), 0, SplitMode.WHOLE, 4, null);
        assertEquals(1, b.splitCount);
    }

    @Test
    public void noConfigMeansNoCharges() {
        Bill b = BillCalculator.computeBill(Arrays.asList(order(500, OrderStatus.SERVED)),
                null, 0, SplitMode.WHOLE, 1, null);
        assertEquals(500, b.total);
    }
}
