package com.dinelink.core.cart;

import com.dinelink.core.model.CartLine;

import java.util.List;

/**
 * OBSERVER pattern: anything that wants to react when the cart changes.
 * Two observers are registered in the guest app: the {@code GuestViewModel} (pushes the new cart
 * into LiveData so the Menu and Cart screens redraw) and the {@link CartAutoSaver} (saves the
 * cart to a file in the background).
 */
public interface CartListener {

    /**
     * Called after every change.
     *
     * @param snapshot a read-only copy of the cart lines at the moment of the change
     */
    void onCartChanged(List<CartLine> snapshot);
}
