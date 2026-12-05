package com.homa.payment.domain;

import java.time.Instant;
import java.util.Objects;

/**
 * What Payment knows of a provider's payout account, as the Provider context last announced it: the account's
 * reference, and whether it is verified. A changed account is not verified until it has been checked (SETUP-7). The
 * provider's name never leaves Provider, so a reference is all Payment can send money to.
 */
public record PayoutAccount(ProviderId providerId, String reference, boolean verified, Instant asOf) {

    public PayoutAccount {
        Objects.requireNonNull(providerId, "providerId");
        if (reference == null || reference.isBlank()) {
            throw new IllegalArgumentException("The payout account reference is required");
        }
        Objects.requireNonNull(asOf, "asOf");
    }
}
