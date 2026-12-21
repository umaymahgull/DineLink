package com.dinelink.core.order;

import com.dinelink.core.model.OrderStatus;

/** Waiting for the waiter: may be accepted, rejected or cancelled. */
final class PendingState extends AbstractOrderState {

    @Override
    public String status() {
        return OrderStatus.PENDING;
    }

    @Override
    public boolean canMoveTo(String next) {
        return OrderStatus.ACCEPTED.equals(next) || OrderStatus.REJECTED.equals(next)
                || OrderStatus.CANCELLED.equals(next);
    }

    @Override
    public boolean isActive() {
        return true;
    }
}
