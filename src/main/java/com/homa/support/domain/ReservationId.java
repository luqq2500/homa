package com.homa.support.domain;

/** Names a reservation, as Reservation names it. */
public record ReservationId(String value) {

    public ReservationId {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("The reservation ID is required");
        }
    }
}
