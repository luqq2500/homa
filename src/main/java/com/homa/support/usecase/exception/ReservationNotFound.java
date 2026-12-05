package com.homa.support.usecase.exception;

/**
 * Support does not know this reservation yet, or the person asking is not one of its parties. Both read the same, so
 * nobody can find out which reservations exist.
 */
public final class ReservationNotFound extends RuntimeException {

    public ReservationNotFound(String message) {
        super(message);
    }
}
