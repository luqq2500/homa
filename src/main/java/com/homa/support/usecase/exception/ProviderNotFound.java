package com.homa.support.usecase.exception;

/** Support knows no reservation of this provider, so there is no provider to review or suspend. */
public final class ProviderNotFound extends RuntimeException {

    public ProviderNotFound(String message) {
        super(message);
    }
}
