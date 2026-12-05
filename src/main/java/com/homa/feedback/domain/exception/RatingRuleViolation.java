package com.homa.feedback.domain.exception;

/** A rule about rating Homa was broken. */
public final class RatingRuleViolation extends RuntimeException {

    public RatingRuleViolation(String message) {
        super(message);
    }
}
