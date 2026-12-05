package com.homa.chat.domain;

/** The provider a chat is with, as Provider announces it. */
public record ProviderId(String value) {

    public ProviderId {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("The provider ID is required");
        }
    }
}
