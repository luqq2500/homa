package com.homa.reservation.domain;

import java.time.Duration;
import java.util.Objects;

/**
 * The values Homa sets for every reservation. A checkout copies the ones in force when it starts, so a later change
 * never touches a checkout or a reservation that already exists (P3, RES-9).
 *
 * @param acceptanceWindow how long a provider has to accept a request: 24 hours (RES-16)
 * @param acceptanceLead how long before the job starts the deadline falls at the latest: 1 hour (RES-16)
 */
public record HomaValues(Duration acceptanceWindow, Duration acceptanceLead) {

    public HomaValues {
        Objects.requireNonNull(acceptanceWindow, "acceptanceWindow");
        Objects.requireNonNull(acceptanceLead, "acceptanceLead");
        if (acceptanceWindow.isNegative() || acceptanceWindow.isZero()) {
            throw new IllegalArgumentException("The acceptance window must be longer than zero");
        }
        if (acceptanceLead.isNegative()) {
            throw new IllegalArgumentException("The acceptance lead cannot be negative");
        }
    }

    /** The values in force now. */
    public static HomaValues current() {
        return new HomaValues(Duration.ofHours(24), Duration.ofHours(1));
    }
}
