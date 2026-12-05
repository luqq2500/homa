package com.homa.support.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * The standard reservation as Support knows it: the customer's Saturday job, 10:00 to 14:00 on 12 December 2026 in
 * Malaysia, whose Protection Window ends on Sunday at 14:00.
 */
final class SupportScenes {

    static final ZoneId MALAYSIA = ZoneId.of("Asia/Kuala_Lumpur");
    static final LocalDate SATURDAY = LocalDate.of(2026, 12, 12);
    static final String CUSTOMER_ACCOUNT = "GOOGLE:google-customer";
    static final String PROVIDER_ACCOUNT = "GOOGLE:google-provider";

    private SupportScenes() {}

    static Instant saturdayAt(int hour, int minute) {
        return SATURDAY.atTime(hour, minute).atZone(MALAYSIA).toInstant();
    }

    static Instant sundayAt(int hour, int minute) {
        return SATURDAY.plusDays(1).atTime(hour, minute).atZone(MALAYSIA).toInstant();
    }

    static ReservationFacts theReservation() {
        return new ReservationFacts(
                new ReservationId("reservation-1"),
                new CustomerId("customer-1"),
                CUSTOMER_ACCOUNT,
                new ProviderId("provider-1"),
                PROVIDER_ACCOUNT,
                saturdayAt(10, 0),
                sundayAt(14, 0),
                false);
    }
}
