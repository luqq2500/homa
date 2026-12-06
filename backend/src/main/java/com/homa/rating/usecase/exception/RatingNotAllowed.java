package com.homa.rating.usecase.exception;

/** Homa can be rated only after the reservation is Completed (RATE-1). */
public final class RatingNotAllowed extends RuntimeException {

    public RatingNotAllowed(String message) {
        super(message);
    }
}
