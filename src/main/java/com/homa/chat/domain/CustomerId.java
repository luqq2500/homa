package com.homa.chat.domain;

/** The customer a chat is with, as Customer announces it. */
public record CustomerId(String value) {

    public CustomerId {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("The customer ID is required");
        }
    }
}
