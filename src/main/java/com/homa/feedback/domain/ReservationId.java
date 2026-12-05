package com.homa.feedback.domain;

/** The ID of a reservation, as Reservation announces it. */
public record ReservationId(String value) {

    public ReservationId {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("The reservation ID is required");
        }
    }
}
