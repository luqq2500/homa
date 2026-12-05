package com.homa.provider.domain;

import java.util.UUID;

/** Identifies a provider or a helper. */
public record PersonId(String value) {

    public PersonId {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("The person ID is required");
        }
    }

    public static PersonId generate() {
        return new PersonId(UUID.randomUUID().toString());
    }
}
