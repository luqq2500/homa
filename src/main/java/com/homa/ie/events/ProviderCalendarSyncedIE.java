package com.homa.ie.events;

import com.homa.ie.port.ProviderIE;
import com.homa.kernel.TimeInterval;
import java.time.Instant;
import java.util.List;

/** The time a provider is busy, from its synced calendars. It replaces the busy time of the last event (OFFER-4). */
public record ProviderCalendarSyncedIE(String eventId, Instant occurredAt, String providerId, List<TimeInterval> busy)
        implements ProviderIE {}
