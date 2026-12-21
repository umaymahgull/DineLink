package com.dinelink.core.cart;

import com.dinelink.core.model.CartLine;
import com.dinelink.core.util.Contract;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The guest's cart (the MODEL in MVC, and the SUBJECT in the OBSERVER pattern).
 * Screens never change the cart directly; they go through the ViewModel, which calls this class,
 * and every change is announced to the registered {@link CartListener}s.
 *
 * <p><b>Class invariant:</b> every line has a quantity from {@link #MIN_QTY} to {@link #MAX_QTY},
 * and no two lines are the same dish + size + note (they are merged instead).</p>
 *
 * <p><b>Thread safety:</b> all methods that read or change {@code lines} are {@code synchronized}
 * on this object, and listeners only ever receive deep copies. The background autosave thread
 * therefore never sees a line half-way through a change.</p>
 */
public class Cart {

    /** Smallest quantity a line can have. */
    public static final int MIN_QTY = 1;
    /** Largest quantity of one line (the +/- buttons stop here). */
    public static final int MAX_QTY = 20;

    private final List<CartLine> lines = new ArrayList<>();
    private final List<CartListener> listeners = new CopyOnWriteArrayList<>();

    /** @param listener called after every change (the same listener is not added twice) */
    public void addListener(CartListener listener) {
        if (!listeners.contains(listener)) listeners.add(listener);
    }

    /** @param listener a listener added before; it will not be called any more */
    public void removeListener(CartListener listener) {
        listeners.remove(listener);
    }

    /**
     * Adds a line, or raises the quantity if the same dish / size / note is already in the cart.
     *
     * <p><b>Precondition:</b> {@code line != null} and {@code 1 <= line.qty <= 20}.<br>
     * <b>Postcondition:</b> the item count grows by {@code line.qty} unless the merged line hit
     * {@link #MAX_QTY}; the class invariant still holds.</p>
     *
     * @param line the line to add (it is copied, the caller may keep changing its own object)
     * @throws IllegalArgumentException if the precondition is broken
     */
    public void add(CartLine line) {
        if (line == null || line.qty < MIN_QTY || line.qty > MAX_QTY) {
            throw new IllegalArgumentException("A cart line needs a quantity from 1 to " + MAX_QTY);
        }
        List<CartLine> snapshot;
        synchronized (this) {
            int before = count();
            CartLine existing = findSame(line);
            if (existing != null) {
                existing.qty = Math.min(MAX_QTY, existing.qty + line.qty);
            } else {
                lines.add(CartLineFactory.copy(line));
            }
            Contract.ensure(count() > before || existing != null, "a new line adds items");
            Contract.ensure(count() <= before + line.qty, "count grows by at most line.qty");
            Contract.ensure(invariantHolds(), "every quantity is from 1 to 20");
            snapshot = snapshot();
        }
        notifyListeners(snapshot);
    }

    /**
     * Changes the quantity of one line by {@code delta} (+1 or -1 from the buttons).
     * A quantity of 0 or less removes the line; the quantity never goes above {@link #MAX_QTY}.
     * An index outside the list is ignored (the row may have just been removed).
     *
     * @param index position of the line in the cart
     * @param delta how much to add (negative to take away)
     */
    public void changeQty(int index, int delta) {
        List<CartLine> snapshot;
        synchronized (this) {
            if (index < 0 || index >= lines.size()) return;
            CartLine line = lines.get(index);
            int wanted = line.qty + delta;
            if (wanted < MIN_QTY) lines.remove(index);
            else line.qty = Math.min(MAX_QTY, wanted);
            Contract.ensure(invariantHolds(), "every quantity is from 1 to 20");
            snapshot = snapshot();
        }
        notifyListeners(snapshot);
    }

    /** @param index position of the line to remove; outside the list it is ignored */
    public void remove(int index) {
        List<CartLine> snapshot;
        synchronized (this) {
            if (index < 0 || index >= lines.size()) return;
            lines.remove(index);
            snapshot = snapshot();
        }
        notifyListeners(snapshot);
    }

    /** Empties the cart (after an order is sent). */
    public void clear() {
        synchronized (this) {
            lines.clear();
        }
        notifyListeners(Collections.emptyList());
    }

    /**
     * Replaces the whole cart, for example with the cart loaded from the file at start-up.
     * Lines that would break the invariant are fixed: quantities are kept within 1..20.
     *
     * @param loaded the lines to use (null means empty)
     */
    public void replaceAll(List<CartLine> loaded) {
        List<CartLine> snapshot;
        synchronized (this) {
            lines.clear();
            if (loaded != null) {
                for (CartLine l : loaded) {
                    CartLine copy = CartLineFactory.copy(l);
                    copy.qty = Math.max(MIN_QTY, Math.min(MAX_QTY, copy.qty));
                    lines.add(copy);
                }
            }
            snapshot = snapshot();
        }
        notifyListeners(snapshot);
    }

    /** @return a read-only deep copy of the lines, in cart order */
    public synchronized List<CartLine> snapshot() {
        List<CartLine> copy = new ArrayList<>(lines.size());
        for (CartLine l : lines) copy.add(CartLineFactory.copy(l));
        return Collections.unmodifiableList(copy);
    }

    /** @return number of dishes (sum of quantities), shown on the "View cart" bar */
    public synchronized int count() {
        return lines.stream().mapToInt(l -> l.qty).sum();
    }

    /** @return total price of the cart in rupees */
    public synchronized int subtotal() {
        return lines.stream().mapToInt(CartLine::lineTotal).sum();
    }

    /** @return true when the cart has no lines */
    public synchronized boolean isEmpty() {
        return lines.isEmpty();
    }

    private CartLine findSame(CartLine line) {
        for (CartLine l : lines) {
            if (l.sameChoiceAs(line)) return l;
        }
        return null;
    }

    private boolean invariantHolds() {
        return lines.stream().allMatch(l -> l.qty >= MIN_QTY && l.qty <= MAX_QTY);
    }

    private void notifyListeners(List<CartLine> snapshot) {
        for (CartListener l : listeners) l.onCartChanged(snapshot);
    }
}
