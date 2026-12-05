package com.homa.reservation.domain;


public record ProviderId(String value) {

    public ProviderId {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("The provider ID is required");
        }
    }
}
