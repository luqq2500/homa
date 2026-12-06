package com.homa.support.usecase.exception;

/** Only the customer and the provider of a reservation report it. */
public final class NotInThisReservation extends RuntimeException {

    public NotInThisReservation(String message) {
        super(message);
    }
}
