package com.homa.reservation.usecase.exception;

/** The reservation belongs to someone else. */
public final class NotYourReservation extends RuntimeException {

    public NotYourReservation(String message) {
        super(message);
    }
}
