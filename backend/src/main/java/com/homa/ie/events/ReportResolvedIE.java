package com.homa.ie.events;

import com.homa.ie.port.IntegrationEvent;
import com.homa.kernel.Money;
import com.homa.kernel.TimeInterval;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Support resolved a report. The outcome is PROVIDER_NO_SHOW_CONFIRMED (RPT-6, RPT-7), CUSTOMER_NO_SHOW_CONFIRMED (RPT-10), or OTHER, resolved case by case with no money outcome (RPT-11). */
public record ReportResolvedIE(UUID eventId, Instant occurredAt, String reportId, String reservationId, String outcome) implements IntegrationEvent {}
