package com.homa.rating.usecase.exception;

/** Only the customer and the provider of a reservation rate Homa for it. */
public final class NotInThisReservation extends RuntimeException {

    public NotInThisReservation(String message) {
        super(message);
    }
}
