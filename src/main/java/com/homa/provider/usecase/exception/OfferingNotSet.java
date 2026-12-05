package com.homa.provider.usecase.exception;

/** The provider has not set its offering yet. */
public final class OfferingNotSet extends RuntimeException {

    public OfferingNotSet(String message) {
        super(message);
    }
}
