package com.homa.customer.domain;

import java.util.UUID;

public record CustomerId(String value) {

    public CustomerId {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("The customer ID is required");
        }
    }

    public static CustomerId generate() {
        return new CustomerId(UUID.randomUUID().toString());
    }
}
