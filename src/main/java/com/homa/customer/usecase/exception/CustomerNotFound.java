package com.homa.customer.usecase.exception;

/** There is no customer with this ID. */
public final class CustomerNotFound extends RuntimeException {

    public CustomerNotFound(String message) {
        super(message);
    }
}
