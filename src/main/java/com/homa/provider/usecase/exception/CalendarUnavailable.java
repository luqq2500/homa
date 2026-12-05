package com.homa.provider.usecase.exception;

/** An external calendar could not be read. */
public final class CalendarUnavailable extends RuntimeException {

    public CalendarUnavailable(String message, Throwable cause) {
        super(message, cause);
    }
}
