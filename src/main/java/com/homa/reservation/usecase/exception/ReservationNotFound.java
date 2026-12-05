package com.homa.reservation.usecase.exception;

/**
 * There is no such reservation for the person asking. A reservation that belongs to someone else reads the same,
 * so nobody can find out which reservations exist.
 */
public final class ReservationNotFound extends RuntimeException {

    public ReservationNotFound(String message) {
        super(message);
    }
}
