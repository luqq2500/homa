package com.homa.reservation.domain;


public record CustomerId(String value) {

    public CustomerId {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("The customer ID is required");
        }
    }
}
