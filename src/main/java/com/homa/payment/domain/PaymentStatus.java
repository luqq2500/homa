package com.homa.payment.domain;

/** Where a checkout's payment stands. */
public enum PaymentStatus {
    AWAITING_PAYMENT("Awaiting payment"),
    /** The payment was confirmed and Homa holds the money (PAID-1). */
    HELD("Held"),
    /** Some of the held money went back to the customer. The rest is the provider's earning (PAID-4). */
    PARTLY_REFUNDED("Partly refunded"),
    REFUNDED("Refunded");

    private final String label;

    PaymentStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
