package com.dinelink.core.cart;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.dinelink.core.model.CartLine;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Cart (MODEL + OBSERVER subject). Quantity partitions: invalid (0 or less, more than 20),
 * valid 1..20. Boundaries: 0, 1, 20, 21. Also checks the invariant after merging and the
 * thread-safety of add() from several threads.
 */
public class CartTest {

    private Cart cart;
    private final List<List<CartLine>> notifications = new ArrayList<>();

    private static CartLine line(String id, int price, int qty) {
        CartLine l = new CartLine();
        l.itemId = id;
        l.name = "Dish " + id;
        l.unitPrice = price;
        l.qty = qty;
        return l;
    }

    @Before
    public void setUp() {
        cart = new Cart();
        cart.addListener(notifications::add);
    }

    @Test
    public void add_newDish_addsLineAndNotifies() {
        cart.add(line("karahi", 1850, 2));
        assertEquals(1, cart.snapshot().size());
        assertEquals(2, cart.count());
        assertEquals(3700, cart.subtotal());
        assertEquals(1, notifications.size());
    }

    @Test
    public void add_sameDishSizeAndNote_mergesQuantity() {
        cart.add(line("naan", 120, 2));
        cart.add(line("naan", 120, 3));
        assertEquals(1, cart.snapshot().size());
        assertEquals(5, cart.count());
    }

    @Test
    public void add_sameDishDifferentSize_keepsTwoLines() {
        CartLine half = line("biryani", 700, 1);
        half.sizeName = "Half";
        CartLine full = line("biryani", 1200, 1);
        full.sizeName = "Full";
        cart.add(half);
        cart.add(full);
        assertEquals(2, cart.snapshot().size());
    }

    @Test
    public void add_mergeAboveTwenty_cappedAtMax() {
        cart.add(line("chai", 150, 15));
        cart.add(line("chai", 150, 10));
        assertEquals(Cart.MAX_QTY, cart.snapshot().get(0).qty);
    }

    @Test
    public void add_boundaryOneAndTwenty_accepted() {
        cart.add(line("a", 10, 1));
        cart.add(line("b", 10, 20));
        assertEquals(21, cart.count());
    }

    @Test(expected = IllegalArgumentException.class)
    public void add_quantityZero_throws() {
        cart.add(line("a", 10, 0));
    }

    @Test(expected = IllegalArgumentException.class)
    public void add_quantityTwentyOne_throws() {
        cart.add(line("a", 10, 21));
    }

    @Test(expected = IllegalArgumentException.class)
    public void add_null_throws() {
        cart.add(null);
    }

    @Test
    public void add_callerChangesOwnLineAfterwards_cartNotAffected() {
        CartLine mine = line("lassi", 300, 1);
        cart.add(mine);
        mine.qty = 99;
        assertEquals(1, cart.count());
    }

    @Test
    public void changeQty_plusOne_increases() {
        cart.add(line("a", 10, 1));
        cart.changeQty(0, +1);
        assertEquals(2, cart.count());
    }

    @Test
    public void changeQty_belowOne_removesLine() {
        cart.add(line("a", 10, 1));
        cart.changeQty(0, -1);
        assertTrue(cart.isEmpty());
    }

    @Test
    public void changeQty_aboveTwenty_staysAtTwenty() {
        cart.add(line("a", 10, 20));
        cart.changeQty(0, +1);
        assertEquals(20, cart.count());
    }

    @Test
    public void changeQty_indexOutside_ignoredWithoutNotifying() {
        cart.add(line("a", 10, 1));
        int before = notifications.size();
        cart.changeQty(-1, 1);
        cart.changeQty(5, 1);
        assertEquals(1, cart.count());
        assertEquals(before, notifications.size());
    }

    @Test
    public void remove_validAndInvalidIndex() {
        cart.add(line("a", 10, 1));
        cart.add(line("b", 10, 1));
        cart.remove(7);
        assertEquals(2, cart.snapshot().size());
        cart.remove(0);
        assertEquals("b", cart.snapshot().get(0).itemId);
    }

    @Test
    public void clear_nonEmptyCart_emptiesAndNotifiesEmptyList() {
        cart.add(line("a", 10, 3));
        cart.clear();
        assertTrue(cart.isEmpty());
        assertEquals(0, cart.subtotal());
        assertTrue(notifications.get(notifications.size() - 1).isEmpty());
    }

    @Test
    public void replaceAll_badQuantities_fixedToValidRange() {
        cart.replaceAll(Arrays.asList(line("a", 10, 0), line("b", 10, 50)));
        assertEquals(1, cart.snapshot().get(0).qty);
        assertEquals(20, cart.snapshot().get(1).qty);
    }

    @Test
    public void replaceAll_null_emptyCart() {
        cart.add(line("a", 10, 1));
        cart.replaceAll(null);
        assertTrue(cart.isEmpty());
    }

    @Test(expected = UnsupportedOperationException.class)
    public void snapshot_isReadOnly() {
        cart.add(line("a", 10, 1));
        cart.snapshot().clear();
    }

    @Test
    public void removeListener_noMoreNotifications() {
        CartListener extra = s -> notifications.add(s);
        cart.addListener(extra);
        cart.addListener(extra); // added twice: still called once
        cart.add(line("a", 10, 1));
        assertEquals(2, notifications.size()); // setUp listener + extra
        cart.removeListener(extra);
        cart.add(line("b", 10, 1));
        assertEquals(3, notifications.size());
    }

    /** Concurrency: 8 threads x 100 adds of the same dish must never lose an update or break the cap. */
    @Test
    public void add_fromManyThreads_noLostUpdates() throws Exception {
        Cart shared = new Cart();
        int threads = 8;
        int addsPerThread = 100;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        for (int t = 0; t < threads; t++) {
            String id = "dish" + t;
            pool.execute(() -> {
                try {
                    start.await();
                    for (int i = 0; i < addsPerThread; i++) shared.add(line(id, 1, 1));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
        }
        start.countDown();
        pool.shutdown();
        assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS));
        assertEquals(threads, shared.snapshot().size());            // one merged line per dish
        assertEquals(threads * Cart.MAX_QTY, shared.count());        // each capped at 20
    }
}
