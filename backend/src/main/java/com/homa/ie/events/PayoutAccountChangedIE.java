package com.homa.ie.events;

import com.homa.ie.port.IntegrationEvent;
import java.time.Instant;
import java.util.UUID;

/** A provider's payout account changed or was verified. Payouts wait until the current account is verified (PRV-9). */
public record PayoutAccountChangedIE(UUID eventId, Instant occurredAt, String providerId, String accountReference, boolean verified)
        implements IntegrationEvent {}
