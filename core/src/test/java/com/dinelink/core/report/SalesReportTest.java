package com.dinelink.core.report;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.dinelink.core.model.Order;
import com.dinelink.core.model.OrderItem;
import com.dinelink.core.model.OrderStatus;
import com.dinelink.core.model.Review;
import com.google.firebase.Timestamp;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;

/** Dashboard numbers built with streams. Times are in UTC so the test gives the same hours everywhere. */
public class SalesReportTest {

    private static final TimeZone UTC = TimeZone.getTimeZone("UTC");
    private static final long HOUR = 3_600_000L;
    private static final long TODAY = 1_766_102_400_000L;      // a midnight in UTC
    private static final long YESTERDAY = TODAY - 24 * HOUR;

    private static Order order(long millis, String status, int subtotal, Object... dishes) {
        Order o = new Order();
        o.createdAt = new Timestamp(new Date(millis));
        o.status = status;
        o.subtotal = subtotal;
        for (int i = 0; i < dishes.length; i += 2) {
            OrderItem it = new OrderItem();
            it.name = (String) dishes[i];
            it.qty = (Integer) dishes[i + 1];
            o.items.add(it);
        }
        return o;
    }

    private static Review review(long millis, int stars) {
        Review r = new Review();
        r.createdAt = new Timestamp(new Date(millis));
        r.rating = stars;
        return r;
    }

    @Test
    public void build_countsTodayYesterdayAndSales() {
        List<Order> week = Arrays.asList(
                order(TODAY + 13 * HOUR, OrderStatus.SERVED, 1000, "Karahi", 1),
                order(TODAY + 13 * HOUR + 5, OrderStatus.PENDING, 500, "Naan", 4),
                order(TODAY + 19 * HOUR, OrderStatus.REJECTED, 9999, "Naan", 9),   // not counted
                order(YESTERDAY + 20 * HOUR, OrderStatus.SERVED, 700, "Karahi", 2),
                order(YESTERDAY - 3 * 24 * HOUR, OrderStatus.SERVED, 300, "Lassi", 1));
        SalesReport r = SalesReport.build(week, TODAY, YESTERDAY, UTC);
        assertEquals(2, r.ordersToday());
        assertEquals(1, r.ordersYesterday());
        assertEquals(1500, r.salesToday());
        assertEquals(2, r.perHour()[13]);
        assertEquals(13, r.busiestHour());
    }

    @Test
    public void build_bestSellers_rankedByQuantityThenName() {
        List<Order> week = Arrays.asList(
                order(TODAY + HOUR, OrderStatus.SERVED, 1, "Naan", 4, "Karahi", 1),
                order(YESTERDAY + HOUR, OrderStatus.SERVED, 1, "Karahi", 3, "Chai", 4));
        List<Map.Entry<String, Integer>> top = SalesReport.build(week, TODAY, YESTERDAY, UTC).bestSellers();
        assertEquals(3, top.size());
        assertEquals("Chai", top.get(0).getKey());     // 4, ties broken by name
        assertEquals("Karahi", top.get(1).getKey());   // 4
        assertEquals("Naan", top.get(2).getKey());     // 4
        assertEquals(Integer.valueOf(4), top.get(1).getValue());
    }

    @Test
    public void build_moreThanFiveDishes_onlyTopFive() {
        List<Order> week = new ArrayList<>();
        for (int i = 1; i <= 7; i++) week.add(order(TODAY + HOUR, OrderStatus.SERVED, 1, "Dish" + i, i));
        List<Map.Entry<String, Integer>> top = SalesReport.build(week, TODAY, YESTERDAY, UTC).bestSellers();
        assertEquals(SalesReport.TOP_DISHES, top.size());
        assertEquals("Dish7", top.get(0).getKey());
    }

    @Test
    public void build_noOrders_zerosAndNoBusiestHour() {
        SalesReport r = SalesReport.build(Collections.emptyList(), TODAY, YESTERDAY, UTC);
        assertEquals(0, r.ordersToday());
        assertEquals(-1, r.busiestHour());
        assertArrayEquals(new int[24], r.perHour());
        assertTrue(r.bestSellers().isEmpty());
    }

    @Test
    public void build_orderStillSaving_ignored() {
        Order saving = order(TODAY + HOUR, OrderStatus.PENDING, 100, "Naan", 1);
        saving.createdAt = null;
        assertEquals(0, SalesReport.build(Collections.singletonList(saving), TODAY, YESTERDAY, UTC).ordersToday());
    }

    @Test
    public void busiestHour_tie_earliestHourWins() {
        List<Order> week = Arrays.asList(order(TODAY + 18 * HOUR, OrderStatus.SERVED, 1),
                order(TODAY + 12 * HOUR, OrderStatus.SERVED, 1));
        assertEquals(12, SalesReport.build(week, TODAY, YESTERDAY, UTC).busiestHour());
    }

    @Test
    public void perHour_returnsCopy() {
        SalesReport r = SalesReport.build(Collections.singletonList(order(TODAY + HOUR, OrderStatus.SERVED, 1)), TODAY, YESTERDAY, UTC);
        r.perHour()[1] = 99;
        assertEquals(1, r.perHour()[1]);
    }

    @Test
    public void averageRating_onlyReviewsSinceDate() {
        List<Review> reviews = Arrays.asList(review(TODAY, 5), review(TODAY - HOUR, 4),
                review(TODAY - 30 * 24 * HOUR, 1));
        long since = TODAY - 6 * 24 * HOUR;
        assertEquals(4.5, SalesReport.averageRating(reviews, since).getAsDouble(), 0.001);
        assertEquals(2, SalesReport.reviewCount(reviews, since));
    }

    @Test
    public void averageRating_noReviews_empty() {
        assertFalse(SalesReport.averageRating(Collections.emptyList(), 0).isPresent());
        assertEquals(0, SalesReport.reviewCount(Collections.emptyList(), 0));
    }
}
