package com.homa.support.usecase.exception;

/** Support has no record of that reservation. */
public final class ReservationUnknown extends RuntimeException {

    public ReservationUnknown(String message) {
        super(message);
    }
}
