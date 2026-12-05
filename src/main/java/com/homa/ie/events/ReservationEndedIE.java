package com.homa.ie.events;

import com.homa.ie.port.ReservationIE;
import com.homa.kernel.Money;
import java.time.Instant;

/**
 * A reservation ended without being completed. {@code status} is WITHDRAWN, DECLINED, EXPIRED or CANCELLED. {@code cause}
 * says who cancelled a CANCELLED reservation, CUSTOMER_CANCELLED or PROVIDER_CANCELLED, and is null otherwise. The money
 * outcome says what the customer gets back and what the provider earns, and the two always add up to the total. What the
 * provider earns is paid out when the Protection Window ends, which is {@code protectionWindowEnd} (PAID-4).
 * {@code endedBeforeStart} says whether it ended before the job start, which decides whether its chat stops at once
 * (CHAT-5).
 */
public record ReservationEndedIE(
        String eventId,
        Instant occurredAt,
        String reservationId,
        String customerId,
        String providerId,
        String status,
        String cause,
        Money customerRefund,
        Money providerEarning,
        Instant protectionWindowEnd,
        boolean endedBeforeStart)
        implements ReservationIE {}
