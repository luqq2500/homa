package com.homa.ie.events;

import com.homa.ie.port.SupportIE;
import java.time.Instant;

/**
 * Support confirmed a no-show from a report. {@code noShow} says who did not come, PROVIDER or CUSTOMER, and Reservation
 * decides what each side gets (REPORT-5 to REPORT-8).
 */
public record NoShowConfirmedIE(String eventId, Instant occurredAt, String reservationId, String noShow)
        implements SupportIE {}
