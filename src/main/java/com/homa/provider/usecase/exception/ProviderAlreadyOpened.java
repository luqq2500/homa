package com.homa.provider.usecase.exception;

/** The Google or Apple account already holds a provider account (SETUP-9). */
public final class ProviderAlreadyOpened extends RuntimeException {

    public ProviderAlreadyOpened(String message) {
        super(message);
    }
}
