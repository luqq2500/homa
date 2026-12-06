package com.homa.ie.events;

import com.homa.ie.port.IntegrationEvent;
import java.time.Instant;
import java.util.UUID;

/** Support lifted a provider's suspension; the provider can be reserved again at once (RPT-12, SUP-6). */
public record ProviderSuspensionLiftedIE(UUID eventId, Instant occurredAt, String providerId) implements IntegrationEvent {}
