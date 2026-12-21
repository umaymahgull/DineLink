package com.dinelink.core.order;

import com.dinelink.core.model.OrderStatus;

/** Cooked and waiting at the pass: the waiter carries it out and marks it served. */
final class ReadyState extends AbstractOrderState {

    @Override
    public String status() {
        return OrderStatus.READY;
    }

    @Override
    public boolean canMoveTo(String next) {
        return OrderStatus.SERVED.equals(next);
    }

    @Override
    public boolean isActive() {
        return true;
    }
}
