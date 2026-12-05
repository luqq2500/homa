package com.homa.reservation.usecase.exception;

/** Homa knows no provider with this ID. */
public final class ProviderNotFound extends RuntimeException {

    public ProviderNotFound(String message) {
        super(message);
    }
}
