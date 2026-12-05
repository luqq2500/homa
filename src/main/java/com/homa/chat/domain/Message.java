package com.homa.chat.domain;

import com.homa.chat.domain.exception.ChatRuleViolation;
import java.time.Instant;
import java.util.Optional;

/** One message: words, a photo or both, from one side, at a time. */
public record Message(Party author, String text, Optional<String> photo, Instant sentAt) {

    public Message {
        if (author == null || sentAt == null) {
            throw new IllegalArgumentException("A message needs an author and a time");
        }
        text = text == null ? "" : text.strip();
        photo = photo == null ? Optional.empty() : photo.filter(key -> !key.isBlank());
        if (text.isEmpty() && photo.isEmpty()) {
            throw new ChatRuleViolation("A message needs some words or a photo");
        }
    }
}
