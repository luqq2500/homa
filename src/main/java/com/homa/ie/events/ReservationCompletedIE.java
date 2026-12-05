package com.homa.ie.events;

import com.homa.ie.port.ReservationIE;
import com.homa.kernel.Money;
import java.time.Instant;

/**
 * A provider marked the job Completed. The provider earns {@code providerEarning}, the whole Total, because the hours
 * booked are paid (JOB-2). Payment pays it out once the Protection Window has ended with no open report, which is
 * {@code protectionWindowEnd} at the earliest (PAID-2).
 */
public record ReservationCompletedIE(
        String eventId,
        Instant occurredAt,
        String reservationId,
        String customerId,
        String providerId,
        Money providerEarning,
        Instant protectionWindowEnd)
        implements ReservationIE {}
