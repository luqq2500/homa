package com.homa.support.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/** What the other side said about a report, with a photo and its location if it has them (REPORT-5). */
public record Answer(Party by, String text, Optional<Evidence> evidence, Instant at) {

    public Answer {
        Objects.requireNonNull(by, "by");
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("An answer needs some words");
        }
        text = text.strip();
        Objects.requireNonNull(evidence, "evidence");
        Objects.requireNonNull(at, "at");
    }
}
