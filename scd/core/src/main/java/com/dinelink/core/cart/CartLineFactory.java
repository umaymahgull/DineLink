package com.dinelink.core.cart;

import com.dinelink.core.model.CartLine;
import com.dinelink.core.model.Deal;
import com.dinelink.core.model.DealItem;
import com.dinelink.core.model.MenuItem;
import com.dinelink.core.model.Station;

import java.util.function.Function;

/**
 * FACTORY: the one place that knows how to create a {@link CartLine}.
 * A line can come from a dish (with a size and a note) or from a deal (one line at the deal price,
 * with the deal's dishes written in the note for the kitchen). Callers just ask for a line and do
 * not need to know these rules.
 */
public final class CartLineFactory {

    /** Cart lines for deals use this prefix in {@code itemId}, e.g. "deal:abc123". */
    public static final String DEAL_PREFIX = "deal:";
    /** How the line was added to the cart (the only source in this version). */
    public static final String SOURCE_MANUAL = "manual";

    private CartLineFactory() { }

    /**
     * Builds a cart line for one dish.
     *
     * @param item      the dish
     * @param sizeName  chosen size, or null for one-size dishes
     * @param sizeDelta price change of that size (e.g. -500 for "Half")
     * @param qty       how many
     * @param notes     guest's note for the kitchen; blank means none
     * @param source    how it was added (usually {@link #SOURCE_MANUAL})
     * @return a new line whose unit price already includes the size change
     */
    public static CartLine fromMenuItem(MenuItem item, String sizeName, int sizeDelta, int qty,
                                        String notes, String source) {
        CartLine l = new CartLine();
        l.itemId = item.id;
        l.name = item.name;
        l.unitPrice = item.price + sizeDelta;
        l.qty = qty;
        l.sizeName = sizeName;
        l.spiceLevel = item.spiceLevel;
        l.notes = blankToNull(notes);
        l.station = item.station;
        l.imageUrl = item.imageUrl;
        l.source = source;
        return l;
    }

    /**
     * Builds the single cart line for a deal.
     *
     * @param deal   the deal
     * @param lookup finds a dish by id so its name can go in the note (may return null)
     * @return one line at the deal price, quantity 1, note like "2x Naan, 1x Karahi"
     */
    public static CartLine fromDeal(Deal deal, Function<String, MenuItem> lookup) {
        StringBuilder note = new StringBuilder();
        for (DealItem di : deal.items) {
            MenuItem m = lookup.apply(di.itemId);
            if (note.length() > 0) note.append(", ");
            note.append(di.qty).append("x ").append(m != null ? m.name : di.itemId);
        }
        CartLine l = new CartLine();
        l.itemId = DEAL_PREFIX + deal.id;
        l.name = deal.title;
        l.unitPrice = deal.dealPrice;
        l.qty = 1;
        l.notes = note.toString();
        l.station = Station.OTHER;
        l.imageUrl = deal.imageUrl;
        return l;
    }

    /**
     * @param line a cart line
     * @return an independent copy, so another thread can read it while the original changes
     */
    public static CartLine copy(CartLine line) {
        CartLine c = new CartLine();
        c.itemId = line.itemId;
        c.name = line.name;
        c.unitPrice = line.unitPrice;
        c.qty = line.qty;
        c.sizeName = line.sizeName;
        c.spiceLevel = line.spiceLevel;
        c.notes = line.notes;
        c.station = line.station;
        c.imageUrl = line.imageUrl;
        c.source = line.source;
        return c;
    }

    /** @return true if the line is a deal rather than a single dish */
    public static boolean isDeal(CartLine line) {
        String id = line.itemId;
        return id != null && id.startsWith(DEAL_PREFIX);
    }

    /** @return the deal id of a deal line ("deal:abc" gives "abc"), or null for a normal dish */
    public static String dealId(CartLine line) {
        String id = line.itemId;
        return id != null && id.startsWith(DEAL_PREFIX) ? id.substring(DEAL_PREFIX.length()) : null;
    }

    private static String blankToNull(String s) {
        return s == null || s.trim().isEmpty() ? null : s.trim();
    }
}
