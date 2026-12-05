package com.homa.feedback.infra.security;

/** The person signed in correctly but is not a Homa staff member. */
public final class FeedbackAccessDenied extends RuntimeException {

    public FeedbackAccessDenied(String message) {
        super(message);
    }
}
