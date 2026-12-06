package com.homa.provider.usecase.exception;

/** The identity check did not pass. */
public final class IdentityCheckFailed extends RuntimeException {

    public IdentityCheckFailed(String message) {
        super(message);
    }
}
