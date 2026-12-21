package com.dinelink.core.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

/** Small helper methods on the model classes (black-box, from the screens' point of view). */
public class ModelTest {

    private static OrderItem item(String name, int qty, int price) {
        OrderItem it = new OrderItem();
        it.name = name;
        it.qty = qty;
        it.unitPrice = price;
        return it;
    }

    @Test
    public void order_summaryAndTicket() {
        Order o = new Order();
        o.id = "ab12cd";
        o.items = Arrays.asList(item("Mango Lassi", 2, 300), item("Masala Fries", 1, 400));
        assertEquals("2x Mango Lassi, 1x Masala Fries", o.summary());
        assertEquals("AB12", o.ticket());
        assertEquals(600, o.items.get(0).lineTotal());
    }

    @Test
    public void order_shortOrNullId_dashesTicket() {
        Order o = new Order();
        assertEquals("----", o.ticket());
        o.id = "ab";
        assertEquals("----", o.ticket());
    }

    @Test
    public void order_stateHelpers_followStatus() {
        Order o = new Order();
        assertTrue(o.isActive());                 // new orders are pending
        o.status = OrderStatus.SERVED;
        assertFalse(o.isActive());
        assertTrue(o.isBillable());
        o.status = OrderStatus.CANCELLED;
        assertFalse(o.isBillable());
        assertEquals(OrderStatus.CANCELLED, o.state().status());
    }

    @Test
    public void order_noServerTimeYet_sortsAsNewest() {
        assertEquals(Long.MAX_VALUE, new Order().createdMillis());
    }

    @Test
    public void menuItem_minPriceOverSizes() {
        MenuItem m = new MenuItem();
        m.price = 1500;
        assertEquals(1500, m.minPrice());
        m.sizes = Arrays.asList(new ItemSize("Half", -600), new ItemSize("Family", 900));
        assertEquals(900, m.minPrice());
    }

    @Test
    public void menuItem_containsAnyAndVegetarian() {
        MenuItem m = new MenuItem();
        m.allergens = Arrays.asList(Allergen.DAIRY, Allergen.NUTS);
        assertTrue(m.containsAny(Collections.singletonList(Allergen.NUTS)));
        assertFalse(m.containsAny(Collections.singletonList(Allergen.EGG)));
        assertFalse(m.containsAny(null));
        assertFalse(m.isVegetarian());
        m.tags = Collections.singletonList("vegan");
        assertTrue(m.isVegetarian());
    }

    @Test
    public void appUser_initials() {
        AppUser u = new AppUser();
        u.displayName = "bilal ahmed";
        assertEquals("BA", u.initials());
        u.displayName = "  ";
        u.email = "sara@x.com";
        assertEquals("S", u.initials());
        u.email = null;
        assertEquals("?", u.initials());
    }

    @Test
    public void diningTable_idAndOpen() {
        assertEquals("T04", DiningTable.idForNumber(4));
        assertEquals("T12", DiningTable.idForNumber(12));
        DiningTable t = new DiningTable();
        assertFalse(t.isOpen());
        t.status = TableStatus.OPEN;
        assertFalse(t.isOpen());                  // open but no session yet
        t.sessionId = "S1";
        assertTrue(t.isOpen());
    }

    @Test
    public void cartLine_copyIsIndependentAndSameChoice() {
        CartLine a = new CartLine();
        a.itemId = "x";
        a.sizeName = "Full";
        a.qty = 2;
        CartLine b = com.dinelink.core.cart.CartLineFactory.copy(a);
        assertNotSame(a, b);
        assertTrue(a.sameChoiceAs(b));
        b.qty = 5;
        assertEquals(2, a.qty);
        b.notes = "extra";
        assertFalse(a.sameChoiceAs(b));
    }

    @Test
    public void serviceCall_idCombinesSessionAndType() {
        assertEquals("S1_water", ServiceCall.idFor("S1", CallType.WATER));
    }
}
