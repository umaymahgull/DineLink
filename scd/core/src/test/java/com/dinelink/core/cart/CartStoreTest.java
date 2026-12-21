package com.dinelink.core.cart;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.dinelink.core.exception.CartStorageException;
import com.dinelink.core.model.CartLine;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** File I/O: the cart survives a restart; damaged files raise CartStorageException. */
public class CartStoreTest {

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    private static CartLine line(String id, String size, String notes) {
        CartLine l = new CartLine();
        l.itemId = id;
        l.name = "Name " + id;
        l.unitPrice = 450;
        l.qty = 3;
        l.sizeName = size;
        l.spiceLevel = 2;
        l.notes = notes;
        l.station = "grill";
        l.imageUrl = "dish_tikka";
        return l;
    }

    @Test
    public void saveThenLoad_roundTrip_keepsEveryField() throws Exception {
        CartStore store = new CartStore(new File(folder.getRoot(), "cart.json"));
        store.save(Arrays.asList(line("tikka", "Full", "no onion"), line("naan", null, null)));

        List<CartLine> loaded = new CartStore(new File(folder.getRoot(), "cart.json")).load();
        assertEquals(2, loaded.size());
        CartLine first = loaded.get(0);
        assertEquals("tikka", first.itemId);
        assertEquals(450, first.unitPrice);
        assertEquals(3, first.qty);
        assertEquals("Full", first.sizeName);
        assertEquals("no onion", first.notes);
        assertEquals(2, first.spiceLevel);
        assertEquals("grill", first.station);
        assertEquals("manual", first.source);
        assertNull(loaded.get(1).sizeName); // empty string comes back as null
        assertNull(loaded.get(1).notes);
    }

    @Test
    public void save_twice_secondReplacesFirst() throws Exception {
        CartStore store = new CartStore(new File(folder.getRoot(), "cart.json"));
        store.save(Arrays.asList(line("a", null, null), line("b", null, null)));
        store.save(Collections.singletonList(line("c", null, null)));
        List<CartLine> loaded = store.load();
        assertEquals(1, loaded.size());
        assertEquals("c", loaded.get(0).itemId);
        assertFalse(new File(folder.getRoot(), "cart.json.tmp").exists());
    }

    @Test
    public void load_noFileYet_emptyList() throws Exception {
        CartStore store = new CartStore(new File(folder.getRoot(), "missing.json"));
        assertFalse(store.exists());
        assertTrue(store.load().isEmpty());
    }

    @Test(expected = CartStorageException.class)
    public void load_brokenJson_throwsCartStorageException() throws Exception {
        File f = folder.newFile("cart.json");
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write("{not json".getBytes(StandardCharsets.UTF_8));
        }
        new CartStore(f).load();
    }

    @Test(expected = CartStorageException.class)
    public void save_folderDoesNotExist_throwsCartStorageException() throws Exception {
        new CartStore(new File(folder.getRoot(), "no/such/dir/cart.json")).save(Collections.emptyList());
    }

    @Test
    public void fromJson_oldPreferencesFormat_isRead() throws Exception {
        String old = "[{\"itemId\":\"x\",\"name\":\"X\",\"unitPrice\":10,\"qty\":1}]";
        List<CartLine> lines = CartStore.fromJson(old);
        assertEquals("x", lines.get(0).itemId);
        assertEquals("manual", lines.get(0).source);
    }
}
