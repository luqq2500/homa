package com.homa.reservation.usecase.exception;

/** The signed-in person is not a registered customer, so there is no home address to reserve for (RES-1, RES-3). */
public final class CustomerNotRegistered extends RuntimeException {

    public CustomerNotRegistered(String message) {
        super(message);
    }
}
