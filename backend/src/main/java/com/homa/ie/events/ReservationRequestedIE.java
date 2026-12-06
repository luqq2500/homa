package com.homa.ie.events;

import com.homa.ie.port.IntegrationEvent;
import com.homa.kernel.Money;
import com.homa.kernel.TimeInterval;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** A reservation is Requested: its chat opens, and the provider counts it as open (CHAT-2, PRV-10). It is already Reserved when the provider is Instant (RES-12). */
public record ReservationRequestedIE(UUID eventId, Instant occurredAt, String reservationId, String customerId, String providerId, TimeInterval jobTime, Instant protectionWindowEnd, boolean reservedAtOnce) implements IntegrationEvent {}
