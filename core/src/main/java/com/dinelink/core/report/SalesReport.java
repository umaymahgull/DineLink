package com.dinelink.core.report;

import com.dinelink.core.model.Order;
import com.dinelink.core.model.OrderItem;
import com.dinelink.core.model.Review;

import java.util.AbstractMap;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.TimeZone;
import java.util.stream.Collectors;

/**
 * The numbers on the owner dashboard, worked out with Java streams from a week of orders.
 * Kept out of {@code DashboardFragment} so the maths can be unit-tested without a phone, and so the
 * fragment only has to show the results (the VIEW does not do business logic).
 */
public final class SalesReport {

    /** Hours in a day, the size of {@link #perHour()}. */
    public static final int HOURS_PER_DAY = 24;
    /** How many dishes the "Best sellers" list shows. */
    public static final int TOP_DISHES = 5;

    private final int ordersToday;
    private final int ordersYesterday;
    private final int salesToday;
    private final int[] perHour;
    private final List<Map.Entry<String, Integer>> bestSellers;

    private SalesReport(int ordersToday, int ordersYesterday, int salesToday, int[] perHour,
                        List<Map.Entry<String, Integer>> bestSellers) {
        this.ordersToday = ordersToday;
        this.ordersYesterday = ordersYesterday;
        this.salesToday = salesToday;
        this.perHour = perHour;
        this.bestSellers = bestSellers;
    }

    /**
     * Builds the report. Rejected / cancelled orders and orders still being saved (no time yet)
     * are left out.
     *
     * @param weekOrders     orders of the last 7 days
     * @param todayStart     midnight today, in millis
     * @param yesterdayStart midnight yesterday, in millis
     * @param zone           time zone used to find the hour of an order
     * @return the dashboard numbers
     */
    public static SalesReport build(List<Order> weekOrders, long todayStart, long yesterdayStart, TimeZone zone) {
        List<Order> counted = weekOrders.stream()
                .filter(o -> o.createdAt != null && o.isBillable())
                .collect(Collectors.toList());
        List<Order> today = counted.stream()
                .filter(o -> millis(o) >= todayStart)
                .collect(Collectors.toList());
        int yesterday = (int) counted.stream()
                .filter(o -> millis(o) >= yesterdayStart && millis(o) < todayStart)
                .count();
        int sales = today.stream().mapToInt(o -> o.subtotal).sum();

        int[] hours = new int[HOURS_PER_DAY];
        today.forEach(o -> hours[hourOf(o, zone)]++);

        return new SalesReport(today.size(), yesterday, sales, hours, rankDishes(counted));
    }

    /** Dish name -> total quantity over the week, highest first (ties by name), at most 5. */
    private static List<Map.Entry<String, Integer>> rankDishes(List<Order> orders) {
        Map<String, Integer> counts = orders.stream()
                .flatMap(o -> o.items.stream())
                .collect(Collectors.groupingBy(it -> it.name, Collectors.summingInt((OrderItem it) -> it.qty)));
        return counts.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry.comparingByKey()))
                .limit(TOP_DISHES)
                .map(e -> new AbstractMap.SimpleImmutableEntry<>(e.getKey(), e.getValue()))
                .collect(Collectors.toList());
    }

    /**
     * Average star rating of the reviews written since a moment.
     *
     * @param reviews the latest reviews
     * @param since   only reviews from this time (millis) count
     * @return the average, or empty if there are none
     */
    public static OptionalDouble averageRating(List<Review> reviews, long since) {
        return reviews.stream()
                .filter(r -> r.createdAt != null && r.createdAt.toDate().getTime() >= since)
                .mapToInt(r -> r.rating)
                .average();
    }

    /**
     * @param reviews the latest reviews
     * @param since   only reviews from this time (millis) count
     * @return how many reviews were written since then
     */
    public static int reviewCount(List<Review> reviews, long since) {
        return (int) reviews.stream()
                .filter(r -> r.createdAt != null && r.createdAt.toDate().getTime() >= since)
                .count();
    }

    private static long millis(Order o) {
        return o.createdAt.toDate().getTime();
    }

    private static int hourOf(Order o, TimeZone zone) {
        Calendar c = Calendar.getInstance(zone);
        c.setTime(o.createdAt.toDate());
        return c.get(Calendar.HOUR_OF_DAY);
    }

    /** @return orders placed today */
    public int ordersToday() {
        return ordersToday;
    }

    /** @return orders placed yesterday */
    public int ordersYesterday() {
        return ordersYesterday;
    }

    /** @return today's food sales in rupees (before tax and service) */
    public int salesToday() {
        return salesToday;
    }

    /** @return a copy of today's order count for each hour 0..23 */
    public int[] perHour() {
        return perHour.clone();
    }

    /** @return the earliest hour with the most orders today, or -1 if there were none */
    public int busiestHour() {
        int busiest = -1;
        for (int h = 0; h < HOURS_PER_DAY; h++) {
            if (perHour[h] > 0 && (busiest < 0 || perHour[h] > perHour[busiest])) busiest = h;
        }
        return busiest;
    }

    /** @return top dishes of the week as (name, quantity), best first */
    public List<Map.Entry<String, Integer>> bestSellers() {
        return Collections.unmodifiableList(bestSellers);
    }
}
