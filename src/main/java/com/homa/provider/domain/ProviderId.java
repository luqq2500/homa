package com.homa.provider.domain;

import java.util.UUID;

public record ProviderId(String value) {

    public ProviderId {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("The provider ID is required");
        }
    }

    public static ProviderId generate() {
        return new ProviderId(UUID.randomUUID().toString());
    }
}
