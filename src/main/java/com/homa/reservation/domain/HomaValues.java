package com.homa.reservation.domain;

import java.time.Duration;
import java.util.List;
import java.util.Objects;

/**
 * The values Homa sets for every reservation. A checkout copies the ones in force when it starts, so a later change
 * never touches a checkout or a reservation that already exists (P3, RES-9).
 *
 * @param acceptanceWindow how long a provider has to accept a request: 24 hours (RES-16)
 * @param acceptanceLead how long before the job starts the deadline falls at the latest: 1 hour (RES-16)
 * @param protectionWindowExtension how long after the job end the Protection Window lasts: 24 hours
 * @param completionReminders when a provider is reminded to mark a job Completed, as the time after the job end: at the
 *     job end and 2 hours later (HANDLE-4). Each comes after the one before.
 */
public record HomaValues(
        Duration acceptanceWindow,
        Duration acceptanceLead,
        Duration protectionWindowExtension,
        List<Duration> completionReminders) {

    public HomaValues {
        Objects.requireNonNull(acceptanceWindow, "acceptanceWindow");
        Objects.requireNonNull(acceptanceLead, "acceptanceLead");
        requireLongerThanZero(acceptanceWindow, "The acceptance window must be longer than zero");
        if (acceptanceLead.isNegative()) {
            throw new IllegalArgumentException("The acceptance lead cannot be negative");
        }
        Objects.requireNonNull(protectionWindowExtension, "protectionWindowExtension");
        requireLongerThanZero(protectionWindowExtension, "The Protection Window must last past the job end");
        completionReminders = eachAfterTheOneBefore(completionReminders);
    }

    /** The values in force now. */
    public static HomaValues current() {
        return new HomaValues(
                Duration.ofHours(24), Duration.ofHours(1), Duration.ofHours(24), List.of(Duration.ZERO, Duration.ofHours(2)));
    }

    private static void requireLongerThanZero(Duration duration, String message) {
        if (duration.isNegative() || duration.isZero()) {
            throw new IllegalArgumentException(message);
        }
    }

    private static List<Duration> eachAfterTheOneBefore(List<Duration> reminders) {
        Objects.requireNonNull(reminders, "completionReminders");
        Duration before = Duration.ofNanos(-1);
        for (Duration reminder : reminders) {
            if (reminder.compareTo(before) <= 0) {
                throw new IllegalArgumentException("A reminder comes at the job end or later, and after the one before it");
            }
            before = reminder;
        }
        return List.copyOf(reminders);
    }
}
