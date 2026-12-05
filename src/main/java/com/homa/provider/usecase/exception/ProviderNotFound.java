package com.homa.provider.usecase.exception;

/** There is no such provider, or the signed-in user has no provider account. */
public final class ProviderNotFound extends RuntimeException {

    public ProviderNotFound(String message) {
        super(message);
    }
}
