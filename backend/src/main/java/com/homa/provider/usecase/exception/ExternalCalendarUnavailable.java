package com.homa.provider.usecase.exception;

/** The external calendar could not be read. */
public final class ExternalCalendarUnavailable extends RuntimeException {

    public ExternalCalendarUnavailable(String message) {
        super(message);
    }
}
