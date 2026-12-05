package com.homa.chat.usecase.exception;

/** Homa knows no provider with this ID that can be asked a question. */
public final class ProviderNotFound extends RuntimeException {

    public ProviderNotFound(String message) {
        super(message);
    }
}
