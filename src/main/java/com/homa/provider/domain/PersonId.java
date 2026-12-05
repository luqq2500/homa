package com.homa.provider.domain;

import java.util.UUID;

/** Identifies a provider or a helper. */
public record PersonId(String value) {

    public PersonId {
        Texts.require(value, "The person ID");
    }

    public static PersonId generate() {
        return new PersonId(UUID.randomUUID().toString());
    }
}
