package com.homa.payment.domain;

/** How the payment provider names one payment. A checkout can be paid more than once, each time with its own. */
public record PaymentReference(String value) {

    public PaymentReference {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("The payment reference is required");
        }
    }
}
