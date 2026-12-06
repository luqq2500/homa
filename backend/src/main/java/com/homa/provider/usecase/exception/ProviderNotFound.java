package com.homa.provider.usecase.exception;

/** There is no such provider. */
public final class ProviderNotFound extends RuntimeException {

    public ProviderNotFound(String message) {
        super(message);
    }
}
