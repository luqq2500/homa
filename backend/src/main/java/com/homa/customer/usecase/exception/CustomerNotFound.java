package com.homa.customer.usecase.exception;

/** There is no such customer. */
public final class CustomerNotFound extends RuntimeException {

    public CustomerNotFound(String message) {
        super(message);
    }
}
