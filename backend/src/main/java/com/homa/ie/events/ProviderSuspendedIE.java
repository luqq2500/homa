package com.homa.ie.events;

import com.homa.ie.port.IntegrationEvent;
import java.time.Instant;
import java.util.UUID;

/** Support suspended a provider after a customer's report on it was resolved (RPT-12, SUP-6). */
public record ProviderSuspendedIE(UUID eventId, Instant occurredAt, String providerId, String reportId) implements IntegrationEvent {}
