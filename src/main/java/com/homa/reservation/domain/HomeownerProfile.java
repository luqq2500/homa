package com.homa.reservation.domain;

import java.time.Instant;
import java.util.Objects;

/** What Reservation knows of a homeowner, as the Homeowner context last announced it: who they are and where they live. */
public record HomeownerProfile(HomeownerId id, String account, HomeAddress address, Instant asOf) {

    public HomeownerProfile {
        Objects.requireNonNull(id, "id");
        Texts.require(account, "The Google or Apple account");
        Objects.requireNonNull(address, "address");
        Objects.requireNonNull(asOf, "asOf");
    }
}
