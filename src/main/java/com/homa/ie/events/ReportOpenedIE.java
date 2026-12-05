package com.homa.ie.events;

import com.homa.ie.port.SupportIE;
import java.time.Instant;

/** A customer or a provider filed a report about a reservation. Its payout waits until the report is resolved (PAID-2, PAID-4). */
public record ReportOpenedIE(String eventId, Instant occurredAt, String reportId, String reservationId)
        implements SupportIE {}
