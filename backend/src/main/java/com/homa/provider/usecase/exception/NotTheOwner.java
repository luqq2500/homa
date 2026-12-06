package com.homa.provider.usecase.exception;

/** Only the owner acts for the provider (PRV-7). */
public final class NotTheOwner extends RuntimeException {

    public NotTheOwner(String message) {
        super(message);
    }
}
