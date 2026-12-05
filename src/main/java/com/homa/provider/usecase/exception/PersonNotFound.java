package com.homa.provider.usecase.exception;

/** There is no such person on the provider's team. */
public final class PersonNotFound extends RuntimeException {

    public PersonNotFound(String message) {
        super(message);
    }
}
