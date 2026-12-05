package com.homa.reservation.domain;

import java.time.Instant;
import java.util.Objects;

/** What Reservation knows of a customer, as the Customer context last announced it: who they are and where they live. */
public record CustomerProfile(CustomerId id, String account, HomeAddress address, Instant asOf) {

    public CustomerProfile {
        Objects.requireNonNull(id, "id");
        if (account == null || account.isBlank()) {
            throw new IllegalArgumentException("The Google or Apple account is required");
        }
        Objects.requireNonNull(address, "address");
        Objects.requireNonNull(asOf, "asOf");
    }
}
