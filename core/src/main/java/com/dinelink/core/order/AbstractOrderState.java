package com.dinelink.core.order;

/**
 * Default behaviour shared by every state: no next status, not active, charged on the bill,
 * not using a kitchen station. Each concrete state overrides only what is different about it.
 */
abstract class AbstractOrderState implements OrderState {

    @Override
    public boolean canMoveTo(String nextStatus) {
        return false;
    }

    @Override
    public boolean isActive() {
        return false;
    }

    @Override
    public boolean isBillable() {
        return true;
    }

    @Override
    public boolean usesKitchenStation() {
        return false;
    }
}
