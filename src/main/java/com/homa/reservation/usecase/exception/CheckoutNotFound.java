package com.homa.reservation.usecase.exception;

/** A payment was confirmed for a checkout that Reservation never started. */
public final class CheckoutNotFound extends RuntimeException {

    public CheckoutNotFound(String message) {
        super(message);
    }
}
