package com.dinelink.core.cart;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.dinelink.core.model.CartLine;
import com.dinelink.core.model.Deal;
import com.dinelink.core.model.DealItem;
import com.dinelink.core.model.MenuItem;
import com.dinelink.core.model.Station;

import org.junit.Test;

import java.util.Arrays;

/** FACTORY tests: lines from a dish and from a deal. */
public class CartLineFactoryTest {

    private static MenuItem dish(String id, String name, int price) {
        MenuItem m = new MenuItem();
        m.id = id;
        m.name = name;
        m.price = price;
        m.spiceLevel = 2;
        m.station = Station.GRILL;
        m.imageUrl = "dish_" + id;
        return m;
    }

    @Test
    public void fromMenuItem_withSize_unitPriceIncludesDelta() {
        CartLine l = CartLineFactory.fromMenuItem(dish("karahi", "Chicken Karahi", 2400), "Half", -900, 2, " extra spicy ", "manual");
        assertEquals("karahi", l.itemId);
        assertEquals(1500, l.unitPrice);
        assertEquals(3000, l.lineTotal());
        assertEquals("Half", l.sizeName);
        assertEquals("extra spicy", l.notes);
        assertEquals(Station.GRILL, l.station);
        assertEquals(2, l.spiceLevel);
    }

    @Test
    public void fromMenuItem_blankNote_storedAsNull() {
        assertNull(CartLineFactory.fromMenuItem(dish("a", "A", 100), null, 0, 1, "   ", "manual").notes);
        assertNull(CartLineFactory.fromMenuItem(dish("a", "A", 100), null, 0, 1, null, "manual").notes);
    }

    @Test
    public void fromDeal_dishesListedInNote() {
        Deal d = new Deal();
        d.id = "fam";
        d.title = "Family Deal";
        d.dealPrice = 3999;
        d.items = Arrays.asList(new DealItem("naan", 4), new DealItem("gone", 1));
        CartLine l = CartLineFactory.fromDeal(d, id -> "naan".equals(id) ? dish("naan", "Naan", 60) : null);
        assertEquals("deal:fam", l.itemId);
        assertEquals(3999, l.unitPrice);
        assertEquals(1, l.qty);
        assertEquals("4x Naan, 1x gone", l.notes); // unknown dish falls back to its id
        assertEquals(Station.OTHER, l.station);
        assertTrue(CartLineFactory.isDeal(l));
        assertEquals("fam", CartLineFactory.dealId(l));
    }

    @Test
    public void isDeal_normalDishOrNullId_false() {
        assertFalse(CartLineFactory.isDeal(CartLineFactory.fromMenuItem(dish("a", "A", 1), null, 0, 1, null, "manual")));
        assertFalse(CartLineFactory.isDeal(new CartLine()));
    }
}
