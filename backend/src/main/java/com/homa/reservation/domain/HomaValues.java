package com.homa.reservation.domain;

import java.time.Duration;

/**
 * The values Homa sets that a reservation keeps from checkout (P3, RES-8). Each is defined once, under its name on the
 * Features page's Homa-set values table; a change is a one-line edit here plus its test.
 */
public record HomaValues(
        int platformFeeBasisPoints,
        Duration freeCancellationNotice,
        Duration acceptanceWindow,
        Duration acceptanceMargin,
        Duration protectionWindowAfterJobEnd,
        Duration bookingHorizon,
        Duration durationStep,
        Duration completionReminderDelay) {

    /** "Platform fee": 15.5% of every payout, as basis points. */
    public static final int PLATFORM_FEE_BASIS_POINTS = 1550;

    public static HomaValues current() {
        return new HomaValues(
                PLATFORM_FEE_BASIS_POINTS,
                Duration.ofHours(24), // "Free cancellation": until 24 hours before the job start
                Duration.ofHours(24), // "Acceptance deadline": 24 hours after the request ...
                Duration.ofHours(1), //   ... or 1 hour before the job start, whichever is first
                Duration.ofHours(24), // "Protection Window": until 24 hours after the job end
                Duration.ofDays(30), //  "Booking horizon": a job starts at most 30 days after the reservation is made
                Duration.ofMinutes(15), // "Duration": in 15-minute steps
                Duration.ofHours(2)); // "Completion reminders": at the job end and 2 hours later
    }
}
