package com.homa.customer.usecase.exception;

/** This sign-in already holds a customer account (CUS-2). */
public final class CustomerAlreadyRegistered extends RuntimeException {

    public CustomerAlreadyRegistered(String message) {
        super(message);
    }
}
