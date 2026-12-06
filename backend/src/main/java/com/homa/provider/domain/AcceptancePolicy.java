package com.homa.provider.domain;

import java.time.Duration;

/** How a provider takes reservations: Instant reserves at once, Request waits for the provider (OFR-5, RES-12, RES-13). */
public enum AcceptancePolicy {
    INSTANT(Duration.ofHours(1)),
    REQUEST(Duration.ofHours(2));

    private final Duration lowestMinimumNotice;

    AcceptancePolicy(Duration lowestMinimumNotice) {
        this.lowestMinimumNotice = lowestMinimumNotice;
    }

    /** The lowest minimum notice this policy allows (OFR-6): 1 hour for Instant, 2 hours for Request. */
    public Duration lowestMinimumNotice() {
        return lowestMinimumNotice;
    }
}
