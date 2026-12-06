package com.homa.support.usecase.exception;

/** Only people Homa adds as Support can sign in to the console (SUP-1). */
public final class NotAllowListed extends RuntimeException {

    public NotAllowListed(String message) {
        super(message);
    }
}
