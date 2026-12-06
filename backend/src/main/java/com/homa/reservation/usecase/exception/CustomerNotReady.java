package com.homa.reservation.usecase.exception;

/** The customer hasn't finished registering or hasn't verified their phone (CUS-3). */
public final class CustomerNotReady extends RuntimeException {

    public CustomerNotReady(String message) {
        super(message);
    }
}
