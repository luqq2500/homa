package com.homa.customer.usecase.exception;

/** The Google or Apple account already holds a customer account (RES-2). */
public final class CustomerAlreadyRegistered extends RuntimeException {

    public CustomerAlreadyRegistered(String message) {
        super(message);
    }
}
