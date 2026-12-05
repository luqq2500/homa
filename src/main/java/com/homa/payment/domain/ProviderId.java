package com.homa.payment.domain;

/** The provider a payout is paid to. */
public record ProviderId(String value) {

    public ProviderId {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("The provider ID is required");
        }
    }
}
