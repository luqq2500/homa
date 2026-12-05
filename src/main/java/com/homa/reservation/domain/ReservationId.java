package com.homa.reservation.domain;

import java.util.UUID;

public record ReservationId(String value) {

    public ReservationId {
        Texts.require(value, "The reservation ID");
    }

    /** A new reservation starts as a checkout, and keeps the same ID when the payment makes it a reservation. */
    public static ReservationId generate() {
        return new ReservationId(UUID.randomUUID().toString());
    }
}
