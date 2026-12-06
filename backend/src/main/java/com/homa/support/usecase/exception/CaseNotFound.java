package com.homa.support.usecase.exception;

/** There is no such case. */
public final class CaseNotFound extends RuntimeException {

    public CaseNotFound(String message) {
        super(message);
    }
}
