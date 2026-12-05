package com.homa.support.usecase.exception;

/** The provider is not suspended, so there is no suspension to lift. */
public final class SuspensionNotFound extends RuntimeException {

    public SuspensionNotFound(String message) {
        super(message);
    }
}
