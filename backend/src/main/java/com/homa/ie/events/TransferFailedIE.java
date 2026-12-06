package com.homa.ie.events;

import com.homa.ie.port.IntegrationEvent;
import com.homa.kernel.Money;
import java.time.Instant;
import java.util.UUID;

/** A payout transfer failed twice, so Support opens a case and takes over (RES-27). */
public record TransferFailedIE(UUID eventId, Instant occurredAt, String payoutId, String reservationId, String providerId, Money amount)
        implements IntegrationEvent {}
