package com.homa.ie.events;

import com.homa.ie.port.SupportIE;
import java.time.Instant;

/** Support suspended a provider: it is no longer reservable, and its unfinished reservations end (REPORT-10, REPORT-11). */
public record ProviderSuspendedIE(String eventId, Instant occurredAt, String providerId, String reason)
        implements SupportIE {}
