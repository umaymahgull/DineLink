package com.dinelink.staff;

import com.dinelink.core.data.OrderRepository;
import com.dinelink.core.data.BillRepository;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.dinelink.core.model.Order;
import com.dinelink.core.model.Review;
import com.dinelink.core.report.SalesReport;
import com.dinelink.core.ui.BaseFragment;
import com.dinelink.core.ui.LineViews;
import com.dinelink.core.util.Money;
import com.dinelink.staff.databinding.FragmentDashboardBinding;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.TimeZone;

/**
 * Owner dashboard. Reads the last 7 days of orders and the latest reviews from Firestore
 * and counts today's orders, sales, the busiest hour, best sellers and the average rating.
 */
public class DashboardFragment extends BaseFragment {

    private FragmentDashboardBinding b;
    private List<Order> weekOrders = new ArrayList<>();
    private List<Review> reviews = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle s) {
        b = FragmentDashboardBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        // One listener for the last 7 days of orders; today, yesterday and the week are worked out from it
        listen(OrderRepository.observeOrdersSince(startOfDay(WEEK_START_DAY), list -> {
            weekOrders = list;
            renderNumbers();
        }));
        listen(BillRepository.observeRecentReviews(list -> {
            reviews = list;
            renderRating();
        }));
    }

    /** Midnight, daysFromToday days away (0 = today, -1 = yesterday). */
    private static Date startOfDay(int daysFromToday) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        c.add(Calendar.DAY_OF_YEAR, daysFromToday);
        return c.getTime();
    }

    // ------------------------------------------------------------------ numbers

    /** First and last hour drawn on the chart (the restaurant is busy from 10 am to 11 pm). */
    private static final int CHART_FIRST_HOUR = 10;
    private static final int CHART_LAST_HOUR = 23;
    private static final int NOON = 12;
    private static final int WEEK_START_DAY = -6;

    /** Shows today's numbers; all the counting is done by {@link SalesReport}. */
    private void renderNumbers() {
        if (b == null) return;
        SalesReport report = SalesReport.build(weekOrders, startOfDay(0).getTime(),
                startOfDay(-1).getTime(), TimeZone.getDefault());
        renderOrdersAndSales(b, report);
        renderBusiestHour(b, report);
        renderBestSellers(b, report);
    }

    private static void renderOrdersAndSales(FragmentDashboardBinding b, SalesReport report) {
        b.ordersValue.setText(String.valueOf(report.ordersToday()));
        int diff = report.ordersToday() - report.ordersYesterday();
        b.ordersDetail.setText(diff == 0 ? "same as yesterday"
                : (diff > 0 ? "up " + diff : "down " + (-diff)) + " on yesterday");
        b.salesValue.setText(Money.format(report.salesToday()));
        b.salesDetail.setText("food, before tax and service");
    }

    private static void renderBusiestHour(FragmentDashboardBinding b, SalesReport report) {
        int[] perHour = report.perHour();
        int busiest = report.busiestHour();
        b.busiestValue.setText(busiest < 0 ? "-" : hourLabel(busiest));
        b.busiestDetail.setText(busiest < 0 ? "no orders yet" : perHour[busiest] + " orders");

        int[] values = new int[CHART_LAST_HOUR - CHART_FIRST_HOUR + 1];
        String[] labels = new String[values.length];
        for (int h = CHART_FIRST_HOUR; h <= CHART_LAST_HOUR; h++) {
            values[h - CHART_FIRST_HOUR] = perHour[h];
            labels[h - CHART_FIRST_HOUR] = String.valueOf(h > NOON ? h - NOON : h);
        }
        b.hourChart.setData(values, labels, busiest >= CHART_FIRST_HOUR ? busiest - CHART_FIRST_HOUR : -1);
    }

    private static void renderBestSellers(FragmentDashboardBinding b, SalesReport report) {
        List<Map.Entry<String, Integer>> ranked = report.bestSellers();
        b.bestSellers.removeAllViews();
        for (int i = 0; i < ranked.size(); i++) {
            Map.Entry<String, Integer> e = ranked.get(i);
            LineViews.addLine(b.bestSellers, (i + 1) + ".", e.getKey(), null, String.valueOf(e.getValue()));
        }
        if (ranked.isEmpty()) LineViews.addLine(b.bestSellers, "", "No orders this week yet", null, "");
    }

    private static String hourLabel(int h) {
        if (h == 0) return "12 am";
        if (h < NOON) return h + " am";
        if (h == NOON) return "12 pm";
        return (h - NOON) + " pm";
    }

    private void renderRating() {
        if (b == null) return;
        long since = startOfDay(WEEK_START_DAY).getTime();
        OptionalDouble average = SalesReport.averageRating(reviews, since);
        if (!average.isPresent()) {
            b.ratingValue.setText("-");
            b.ratingDetail.setText("no reviews this week");
            return;
        }
        int count = SalesReport.reviewCount(reviews, since);
        b.ratingValue.setText(String.format(Locale.US, "%.1f", average.getAsDouble()));
        b.ratingDetail.setText("from " + count + (count == 1 ? " review" : " reviews") + " this week");
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}
