package com.homa.chat.domain;

import com.homa.chat.domain.exception.ChatRuleViolation;
import java.time.Instant;
import java.util.Optional;

/** One message: words, a photo or both, from one side, at a time. */
public record Message(Party author, String text, Optional<String> photo, Instant sentAt) {

    public Message {
        requireAuthorAndTime(author, sentAt);
        text = words(text);
        photo = photoKey(photo);
        requireSomethingSaid(text, photo);
    }

    private static void requireAuthorAndTime(Party author, Instant sentAt) {
        if (author == null || sentAt == null) {
            throw new IllegalArgumentException("A message needs an author and a time");
        }
    }

    private static String words(String text) {
        return text == null ? "" : text.strip();
    }

    private static Optional<String> photoKey(Optional<String> photo) {
        return photo == null ? Optional.empty() : photo.filter(key -> !key.isBlank());
    }

    private static void requireSomethingSaid(String text, Optional<String> photo) {
        if (text.isEmpty() && photo.isEmpty()) {
            throw new ChatRuleViolation("A message needs some words or a photo");
        }
    }
}
