package com.homa.support.usecase.exception;

/** There is no such report. */
public final class ReportNotFound extends RuntimeException {

    public ReportNotFound(String message) {
        super(message);
    }
}
