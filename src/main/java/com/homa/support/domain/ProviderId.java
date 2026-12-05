package com.homa.support.domain;

/** Names a provider, as the other contexts name them. */
public record ProviderId(String value) {

    public ProviderId {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("The provider ID is required");
        }
    }
}
