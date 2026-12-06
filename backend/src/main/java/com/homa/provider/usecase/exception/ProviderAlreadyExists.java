package com.homa.provider.usecase.exception;

/** This sign-in already holds a provider (PRV-2). */
public final class ProviderAlreadyExists extends RuntimeException {

    public ProviderAlreadyExists(String message) {
        super(message);
    }
}
