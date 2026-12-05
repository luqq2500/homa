package com.homa.reservation.domain;

import java.util.UUID;

public record ReservationId(String value) {

    public ReservationId {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("The reservation ID is required");
        }
    }

    /** A new reservation starts as a checkout, and keeps the same ID when the payment makes it a reservation. */
    public static ReservationId generate() {
        return new ReservationId(UUID.randomUUID().toString());
    }
}
