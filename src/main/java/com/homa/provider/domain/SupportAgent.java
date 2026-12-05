package com.homa.provider.domain;

/** A member of Homa's Support team. */
public record SupportAgent(String id) {

    public SupportAgent {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("The Support agent ID is required");
        }
    }
}
