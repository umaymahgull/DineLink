package com.dinelink.core.order;

import com.dinelink.core.cart.CartLineFactory;
import com.dinelink.core.exception.OrderValidationException;
import com.dinelink.core.model.CartLine;
import com.dinelink.core.util.Contract;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * BUILDER pattern: assembles the Firestore document for a new order step by step and checks it
 * before it is sent.
 *
 * <p>An order needs a session, a table, who placed it, the cart lines, a note and two availability
 * checks. Before, all of this was done inside one 59-line method of {@code GuestViewModel}. The
 * builder gives each part a named step, so the ViewModel now reads like a sentence:</p>
 * <pre>
 *   Map&lt;String, Object&gt; order = new OrderBuilder()
 *           .session(sessionId).table(tableId, tableNumber).placedBy(uid, name)
 *           .lines(cart).note(note)
 *           .dishAvailable(id -&gt; ...).dealActive(id -&gt; ...)
 *           .build();
 * </pre>
 */
public class OrderBuilder {

    /** Most cart lines allowed in one order. */
    public static final int MAX_LINES = 30;
    /** Shown when the cart is empty. */
    public static final String MSG_EMPTY = "Your cart is empty.";
    /** Shown when the cart has more than {@link #MAX_LINES} lines. */
    public static final String MSG_TOO_MANY = "Too many lines in one order (max " + MAX_LINES + ").";
    private static final String MSG_GONE = " is no longer available. Remove it from your cart.";

    private String sessionId;
    private String tableId;
    private int tableNumber;
    private String placedByUid;
    private String placedByName;
    private String note;
    private final List<CartLine> lines = new ArrayList<>();
    private Predicate<String> dishAvailable = id -> true;
    private Predicate<String> dealActive = id -> true;

    /** @param sessionId the table visit this order belongs to */
    public OrderBuilder session(String sessionId) {
        this.sessionId = sessionId;
        return this;
    }

    /**
     * @param tableId     e.g. "T04"
     * @param tableNumber e.g. 4
     */
    public OrderBuilder table(String tableId, int tableNumber) {
        this.tableId = tableId;
        this.tableNumber = tableNumber;
        return this;
    }

    /**
     * @param uid  user id of the guest who pressed "Place order"
     * @param name the guest's name at the table
     */
    public OrderBuilder placedBy(String uid, String name) {
        this.placedByUid = uid;
        this.placedByName = name;
        return this;
    }

    /** @param cartLines the lines to order (copied) */
    public OrderBuilder lines(List<CartLine> cartLines) {
        lines.clear();
        if (cartLines != null) lines.addAll(cartLines);
        return this;
    }

    /** @param note the guest's note for the whole order; blank means none */
    public OrderBuilder note(String note) {
        this.note = note == null || note.trim().isEmpty() ? null : note.trim();
        return this;
    }

    /** @param check answers "is this dish id on the menu and not sold out?" */
    public OrderBuilder dishAvailable(Predicate<String> check) {
        this.dishAvailable = check;
        return this;
    }

    /** @param check answers "is this deal id still active?" */
    public OrderBuilder dealActive(Predicate<String> check) {
        this.dealActive = check;
        return this;
    }

    /**
     * Checks the order and builds the Firestore fields.
     *
     * <p><b>Preconditions:</b> session, table and placedBy were set (a programming error if not).<br>
     * <b>Postconditions:</b> one item per cart line, and {@code subtotal} equals the sum of
     * {@code qty * unitPrice} of the items.</p>
     *
     * @return the order fields; {@code OrderRepository.placeOrder} adds status and createdAt
     * @throws OrderValidationException if the guest must change the cart first (message is for the guest)
     * @throws IllegalStateException    if a required step was skipped
     */
    public Map<String, Object> build() throws OrderValidationException {
        if (sessionId == null || tableId == null || placedByUid == null) {
            throw new IllegalStateException("session, table and placedBy must be set before build()");
        }
        if (lines.isEmpty()) throw new OrderValidationException(MSG_EMPTY);
        if (lines.size() > MAX_LINES) throw new OrderValidationException(MSG_TOO_MANY);

        List<Map<String, Object>> items = new ArrayList<>();
        int subtotal = 0;
        for (CartLine line : lines) {
            requireAvailable(line);
            items.add(itemFields(line));
            subtotal += line.lineTotal();
        }

        Map<String, Object> order = new HashMap<>();
        order.put("sessionId", sessionId);
        order.put("tableId", tableId);
        order.put("tableNumber", tableNumber);
        order.put("placedByUid", placedByUid);
        order.put("placedByName", placedByName);
        order.put("items", items);
        order.put("subtotal", subtotal);
        order.put("note", note);
        order.put("source", CartLineFactory.SOURCE_MANUAL);

        Contract.ensure(items.size() == lines.size(), "one item per cart line");
        return order;
    }

    private void requireAvailable(CartLine line) throws OrderValidationException {
        boolean ok = CartLineFactory.isDeal(line)
                ? dealActive.test(CartLineFactory.dealId(line))
                : dishAvailable.test(line.itemId);
        if (!ok) throw new OrderValidationException(line.name + MSG_GONE);
    }

    private static Map<String, Object> itemFields(CartLine l) {
        Map<String, Object> it = new HashMap<>();
        it.put("itemId", l.itemId);
        it.put("name", l.name);
        it.put("qty", l.qty);
        it.put("unitPrice", l.unitPrice);
        it.put("sizeName", l.sizeName);
        it.put("spiceLevel", l.spiceLevel);
        it.put("notes", l.notes);
        it.put("station", l.station);
        return it;
    }
}
