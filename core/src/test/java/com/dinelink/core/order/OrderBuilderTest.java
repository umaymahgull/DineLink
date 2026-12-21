package com.dinelink.core.order;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.fail;

import com.dinelink.core.exception.OrderValidationException;
import com.dinelink.core.model.CartLine;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * BUILDER tests. Partitions for the number of lines: 0 (invalid), 1..30 (valid), 31+ (invalid).
 * Boundary values: 0, 1, 30, 31. Each "unavailable" case checks the exact message the guest sees.
 */
public class OrderBuilderTest {

    private static CartLine line(String id, int price, int qty) {
        CartLine l = new CartLine();
        l.itemId = id;
        l.name = "Dish " + id;
        l.unitPrice = price;
        l.qty = qty;
        return l;
    }

    private static List<CartLine> lines(int n) {
        List<CartLine> list = new ArrayList<>();
        for (int i = 0; i < n; i++) list.add(line("d" + i, 100, 1));
        return list;
    }

    private static OrderBuilder base() {
        return new OrderBuilder().session("S1").table("T04", 4).placedBy("uid1", "Ali");
    }

    private static String messageOf(OrderBuilder b) {
        try {
            b.build();
            fail("expected OrderValidationException");
            return null;
        } catch (OrderValidationException e) {
            return e.getMessage();
        }
    }

    @Test
    public void build_validCart_allFieldsAndSubtotal() throws Exception {
        Map<String, Object> order = base().lines(Arrays.asList(line("karahi", 1850, 2), line("naan", 60, 3)))
                .note("  less oil  ").build();
        assertEquals("S1", order.get("sessionId"));
        assertEquals("T04", order.get("tableId"));
        assertEquals(4, order.get("tableNumber"));
        assertEquals("uid1", order.get("placedByUid"));
        assertEquals("Ali", order.get("placedByName"));
        assertEquals(3880, order.get("subtotal"));
        assertEquals("less oil", order.get("note"));
        assertEquals("manual", order.get("source"));
        assertEquals(2, ((List<?>) order.get("items")).size());
    }

    @Test
    public void build_itemFields_copiedFromLine() throws Exception {
        CartLine l = line("tikka", 900, 1);
        l.sizeName = "Full";
        l.notes = "well done";
        l.station = "grill";
        l.spiceLevel = 3;
        Map<?, ?> item = (Map<?, ?>) ((List<?>) base().lines(Collections.singletonList(l)).build().get("items")).get(0);
        assertEquals("tikka", item.get("itemId"));
        assertEquals(900, item.get("unitPrice"));
        assertEquals("Full", item.get("sizeName"));
        assertEquals("well done", item.get("notes"));
        assertEquals("grill", item.get("station"));
        assertEquals(3, item.get("spiceLevel"));
    }

    @Test
    public void build_blankNote_null() throws Exception {
        assertNull(base().lines(lines(1)).note("   ").build().get("note"));
        assertNull(base().lines(lines(1)).note(null).build().get("note"));
    }

    @Test
    public void build_zeroLines_emptyCartMessage() {
        assertEquals(OrderBuilder.MSG_EMPTY, messageOf(base().lines(Collections.emptyList())));
        assertEquals(OrderBuilder.MSG_EMPTY, messageOf(base().lines(null)));
    }

    @Test
    public void build_oneLine_ok() throws Exception {
        assertEquals(100, base().lines(lines(1)).build().get("subtotal"));
    }

    @Test
    public void build_thirtyLines_ok() throws Exception {
        assertEquals(30, ((List<?>) base().lines(lines(30)).build().get("items")).size());
    }

    @Test
    public void build_thirtyOneLines_tooManyMessage() {
        assertEquals(OrderBuilder.MSG_TOO_MANY, messageOf(base().lines(lines(31))));
    }

    @Test
    public void build_soldOutDish_namesTheDish() {
        String msg = messageOf(base().lines(Arrays.asList(line("ok", 1, 1), line("gone", 1, 1)))
                .dishAvailable(id -> !"gone".equals(id)));
        assertEquals("Dish gone is no longer available. Remove it from your cart.", msg);
    }

    @Test
    public void build_inactiveDeal_namesTheDeal() {
        CartLine deal = line("deal:fam", 3999, 1);
        deal.name = "Family Deal";
        String msg = messageOf(base().lines(Collections.singletonList(deal)).dealActive(id -> false));
        assertEquals("Family Deal is no longer available. Remove it from your cart.", msg);
    }

    @Test
    public void build_activeDeal_checksDealNotDish() throws Exception {
        CartLine deal = line("deal:fam", 3999, 1);
        Map<String, Object> order = base().lines(Collections.singletonList(deal))
                .dishAvailable(id -> false)            // would fail if the deal was checked as a dish
                .dealActive("fam"::equals)
                .build();
        assertEquals(3999, order.get("subtotal"));
    }

    @Test(expected = IllegalStateException.class)
    public void build_missingSession_throwsIllegalState() throws Exception {
        new OrderBuilder().table("T01", 1).placedBy("u", "n").lines(lines(1)).build();
    }

    @Test(expected = IllegalStateException.class)
    public void build_missingPlacedBy_throwsIllegalState() throws Exception {
        new OrderBuilder().session("S").table("T01", 1).lines(lines(1)).build();
    }
}
