package com.homa.support.usecase.exception;

/** The provider is suspended already, and a suspension lasts until Support lifts it (REPORT-10). */
public final class ProviderAlreadySuspended extends RuntimeException {

    public ProviderAlreadySuspended(String message) {
        super(message);
    }
}
