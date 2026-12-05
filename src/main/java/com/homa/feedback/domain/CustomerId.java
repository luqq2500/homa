package com.homa.feedback.domain;

/** The customer of a reservation, as Reservation announces it. */
public record CustomerId(String value) {

    public CustomerId {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("The customer ID is required");
        }
    }
}
