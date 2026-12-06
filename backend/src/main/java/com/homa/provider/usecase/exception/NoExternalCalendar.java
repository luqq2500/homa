package com.homa.provider.usecase.exception;

/** The provider has no external calendar to sync. */
public final class NoExternalCalendar extends RuntimeException {

    public NoExternalCalendar(String message) {
        super(message);
    }
}
