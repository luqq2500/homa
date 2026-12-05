package com.homa.provider.domain;

import java.time.Duration;

/** How a provider takes reservations (OFFER-6), and the shortest minimum notice each policy allows (OFFER-7). */
public enum AcceptancePolicy {
    INSTANT(Duration.ofHours(1)),
    REQUEST(Duration.ofHours(2));

    private final Duration shortestNotice;

    AcceptancePolicy(Duration shortestNotice) {
        this.shortestNotice = shortestNotice;
    }

    public Duration shortestNotice() {
        return shortestNotice;
    }
}
