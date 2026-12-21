package com.dinelink.core.order;

import com.dinelink.core.model.OrderStatus;

/** On the stove: the only next step is "ready". */
final class CookingState extends AbstractOrderState {

    @Override
    public String status() {
        return OrderStatus.COOKING;
    }

    @Override
    public boolean canMoveTo(String next) {
        return OrderStatus.READY.equals(next);
    }

    @Override
    public boolean isActive() {
        return true;
    }

    @Override
    public boolean usesKitchenStation() {
        return true;
    }
}
