package com.homa.support.usecase.exception;

/** There is no such report for the person asking. A report about someone else's reservation reads the same. */
public final class ReportNotFound extends RuntimeException {

    public ReportNotFound(String message) {
        super(message);
    }
}
