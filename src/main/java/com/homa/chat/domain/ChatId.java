package com.homa.chat.domain;

import java.util.UUID;

/** Names a chat. A reservation's chat takes the reservation's own ID, so there is only ever one for it. */
public record ChatId(String value) {

    public ChatId {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("The chat ID is required");
        }
    }

    public static ChatId generate() {
        return new ChatId(UUID.randomUUID().toString());
    }
}
