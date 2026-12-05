package com.homa.support.domain;

/** Names a customer, as the other contexts name them. */
public record CustomerId(String value) {

    public CustomerId {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("The customer ID is required");
        }
    }
}
