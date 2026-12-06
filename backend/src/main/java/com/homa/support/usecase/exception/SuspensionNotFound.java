package com.homa.support.usecase.exception;

/** There is no such suspension. */
public final class SuspensionNotFound extends RuntimeException {

    public SuspensionNotFound(String message) {
        super(message);
    }
}
