package com.dinelink.core.model;

/** Allowed values for the "paymentMethod" field. Stored in Firestore as plain strings, never Java enums. */
public final class PaymentMethod {
    private PaymentMethod() { }
    public static final String CASH = "cash";
    public static final String BANK_TRANSFER = "bank_transfer";
    public static final String CARD_SIM = "card_sim";
    public static final String WALLET_SIM = "wallet_sim";
}
