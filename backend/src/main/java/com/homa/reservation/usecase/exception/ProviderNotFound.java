package com.homa.reservation.usecase.exception;

/** There is no such provider to reserve. */
public final class ProviderNotFound extends RuntimeException {

    public ProviderNotFound(String message) {
        super(message);
    }
}
