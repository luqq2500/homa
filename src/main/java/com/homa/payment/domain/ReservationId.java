package com.homa.payment.domain;

/** The reservation a payout is for. A reservation shares its ID with the checkout it came from. */
public record ReservationId(String value) {

    public ReservationId {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("The reservation ID is required");
        }
    }
}
