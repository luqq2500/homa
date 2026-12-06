package com.homa.ie.events;

import com.homa.ie.port.IntegrationEvent;
import com.homa.kernel.Money;
import com.homa.kernel.TimeInterval;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** A report was opened in a reservation's Protection Window: the payout waits for it (RES-23), and the anonymiser skips the reservation (Compliance list). */
public record ReportOpenedIE(UUID eventId, Instant occurredAt, String reportId, String reservationId, String filedBy, String category) implements IntegrationEvent {}
