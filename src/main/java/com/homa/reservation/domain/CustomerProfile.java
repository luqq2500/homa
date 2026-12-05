package com.homa.reservation.domain;

import java.time.Instant;
import java.util.Objects;

/** What Reservation knows of a customer, as the Customer context last announced it: who they are and where they live. */
public record CustomerProfile(CustomerId id, String account, HomeAddress address, Instant asOf) {

    public CustomerProfile {
        Objects.requireNonNull(id, "id");
        Texts.require(account, "The Google or Apple account");
        Objects.requireNonNull(address, "address");
        Objects.requireNonNull(asOf, "asOf");
    }
}
