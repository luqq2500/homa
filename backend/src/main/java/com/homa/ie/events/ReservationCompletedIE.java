package com.homa.ie.events;

import com.homa.ie.port.IntegrationEvent;
import com.homa.kernel.Money;
import com.homa.kernel.TimeInterval;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** A reservation is Completed with its completion media: Payment pays the provider when the Protection Window ends and every report is resolved (RES-23), and both sides can rate Homa (RATE-1). */
public record ReservationCompletedIE(UUID eventId, Instant occurredAt, String reservationId, String customerId, String providerId, Money total, Instant protectionWindowEnd, List<String> completionMedia) implements IntegrationEvent {}
