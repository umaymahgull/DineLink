package com.dinelink.core.order;

/**
 * An end state: served, rejected, cancelled, or a status this version does not know.
 * Nothing can follow it. Rejected and cancelled orders are not charged.
 */
final class FinalState extends AbstractOrderState {

    private final String status;
    private final boolean billable;

    FinalState(String status, boolean billable) {
        this.status = status;
        this.billable = billable;
    }

    @Override
    public String status() {
        return status;
    }

    @Override
    public boolean isBillable() {
        return billable;
    }
}
