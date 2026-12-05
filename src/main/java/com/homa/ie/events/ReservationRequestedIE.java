package com.homa.ie.events;

import com.homa.ie.port.ReservationIE;
import java.time.Instant;

/**
 * A paid checkout became a reservation: Requested, or Reserved at once when the provider takes reservations Instant. It
 * tells who the parties are, with the Google or Apple account each signs in with, and when the job is, and the Protection
 * Window ends at {@code protectionWindowEnd}. A
 * reservation counts as open for its provider until {@code ReservationEndedIE} or {@code ReservationCompletedIE} says
 * otherwise (SETUP-8).
 */
public record ReservationRequestedIE(
        String eventId,
        Instant occurredAt,
        String reservationId,
        String customerId,
        String customerAccount,
        String providerId,
        String providerAccount,
        Instant jobStart,
        Instant jobEnd,
        Instant protectionWindowEnd)
        implements ReservationIE {}
