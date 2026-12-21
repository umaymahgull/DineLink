package com.dinelink.core.order;

import com.dinelink.core.model.OrderStatus;

/** Sent to the kitchen: the cook may start it, or the waiter may still cancel it. */
final class AcceptedState extends AbstractOrderState {

    @Override
    public String status() {
        return OrderStatus.ACCEPTED;
    }

    @Override
    public boolean canMoveTo(String next) {
        return OrderStatus.COOKING.equals(next) || OrderStatus.CANCELLED.equals(next);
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
