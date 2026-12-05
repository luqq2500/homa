package com.homa.ie.events;

import com.homa.ie.port.SupportIE;
import java.time.Instant;

/** Support resolved a report, so it no longer holds the reservation's payout back (PAID-2, PAID-4). */
public record ReportResolvedIE(String eventId, Instant occurredAt, String reportId, String reservationId)
        implements SupportIE {}
