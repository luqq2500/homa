package com.homa.ie.events;

import com.homa.ie.port.ReservationIE;
import com.homa.kernel.Money;
import java.time.Instant;

/**
 * A reservation ended without being completed. {@code status} is WITHDRAWN, DECLINED, EXPIRED or CANCELLED. The money
 * outcome says what the homeowner gets back and what the provider earns, and the two always add up to the total.
 */
public record ReservationEndedIE(
        String eventId,
        Instant occurredAt,
        String reservationId,
        String homeownerId,
        String providerId,
        String status,
        Money homeownerRefund,
        Money providerEarning)
        implements ReservationIE {}
