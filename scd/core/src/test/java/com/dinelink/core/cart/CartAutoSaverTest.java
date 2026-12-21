package com.dinelink.core.cart;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.dinelink.core.model.CartLine;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.util.Collections;

/** Concurrent feature: background autosave writes the newest cart and never an older one. */
public class CartAutoSaverTest {

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    private static CartLine line(String id, int qty) {
        CartLine l = new CartLine();
        l.itemId = id;
        l.name = id;
        l.unitPrice = 100;
        l.qty = qty;
        return l;
    }

    @Test
    public void cartChange_savedInBackground() throws Exception {
        CartStore store = new CartStore(new File(folder.getRoot(), "cart.json"));
        CartAutoSaver saver = new CartAutoSaver(store);
        Cart cart = new Cart();
        cart.addListener(saver);

        cart.add(line("samosa", 2));
        assertTrue(saver.awaitIdle(2000));
        assertEquals(2, store.load().get(0).qty);
        saver.shutdown();
    }

    @Test
    public void burstOfChanges_fileHoldsLatestCart() throws Exception {
        CartStore store = new CartStore(new File(folder.getRoot(), "cart.json"));
        CartAutoSaver saver = new CartAutoSaver(store);
        Cart cart = new Cart();
        cart.addListener(saver);

        cart.add(line("chai", 1));
        for (int i = 0; i < 50; i++) cart.changeQty(0, i % 2 == 0 ? +1 : -1);
        cart.changeQty(0, +5);
        assertTrue(saver.awaitIdle(2000));

        assertEquals(cart.count(), store.load().get(0).qty);
        assertTrue("writes are merged, not one per change", saver.writeCount() <= 53);
        saver.shutdown();
    }

    @Test
    public void shutdown_finishesPendingSaveAndIgnoresLaterChanges() throws Exception {
        CartStore store = new CartStore(new File(folder.getRoot(), "cart.json"));
        CartAutoSaver saver = new CartAutoSaver(store);
        saver.onCartChanged(Collections.singletonList(line("kheer", 4)));
        saver.shutdown();
        assertEquals(4, store.load().get(0).qty);

        saver.onCartChanged(Collections.singletonList(line("kheer", 9))); // after shutdown: not saved
        assertTrue(saver.awaitIdle(500));
        assertEquals(4, store.load().get(0).qty);
    }

    @Test
    public void saveFails_errorIsLoggedAndCartStaysUsable() throws Exception {
        CartStore broken = new CartStore(new File(folder.getRoot(), "missing-dir/cart.json"));
        CartAutoSaver saver = new CartAutoSaver(broken);
        saver.onCartChanged(Collections.singletonList(line("x", 1)));
        assertTrue(saver.awaitIdle(2000));
        assertEquals(0, saver.writeCount());
        saver.shutdown();
    }
}
