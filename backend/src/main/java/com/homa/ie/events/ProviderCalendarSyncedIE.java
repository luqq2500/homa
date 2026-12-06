package com.homa.ie.events;

import com.homa.ie.port.IntegrationEvent;
import com.homa.kernel.TimeInterval;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** A provider's external calendar was synced: the time it makes unavailable (CAL-1, CAL-4, RES-2). */
public record ProviderCalendarSyncedIE(UUID eventId, Instant occurredAt, String providerId, List<TimeInterval> busyBlocks)
        implements IntegrationEvent {}
