package com.homa.reservation.usecase.exception;

/** There is no such reservation. */
public final class ReservationNotFound extends RuntimeException {

    public ReservationNotFound(String message) {
        super(message);
    }
}
