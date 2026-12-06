package com.homa.support.domain;

import com.homa.kernel.Money;
import com.homa.kernel.TimeInterval;
import java.time.Instant;
import java.util.List;
import java.util.Set;

/** What Support knows of a reservation from Reservation's events: who, when, how it ended and its completion media (SUP-4, RES-22). */
public record ReservationFacts(
        String reservationId,
        String customerId,
        String providerId,
        TimeInterval jobTime,
        Instant protectionWindowEnd,
        String status,
        String cause,
        Money refundToCustomer,
        Money earnedByProvider,
        List<String> completionMedia) {

    private static final Set<String> ENDED = Set.of("WITHDRAWN", "DECLINED", "EXPIRED", "CANCELLED");

    public ReservationFacts {
        completionMedia = List.copyOf(completionMedia);
    }

    /** A reservation was Requested: it is open until it ends or is completed. */
    public static ReservationFacts requested(String reservationId, String customerId, String providerId, TimeInterval jobTime, Instant protectionWindowEnd) {
        return new ReservationFacts(reservationId, customerId, providerId, jobTime, protectionWindowEnd, "OPEN", null, null, null, List.of());
    }

    public ReservationFacts ended(String endedStatus, String endedCause, Money refund, Money earned) {
        return new ReservationFacts(reservationId, customerId, providerId, jobTime, protectionWindowEnd, endedStatus, endedCause, refund, earned, completionMedia);
    }

    public ReservationFacts completed(List<String> media) {
        return new ReservationFacts(reservationId, customerId, providerId, jobTime, protectionWindowEnd, "COMPLETED", "COMPLETED", null, null, media);
    }

    public boolean hasEnded() {
        return ENDED.contains(status);
    }

    /** The Protection Window: from the job start until 24 hours after the job end (Definitions). */
    public TimeInterval protectionWindow() {
        return new TimeInterval(jobTime.start(), protectionWindowEnd);
    }
}
