package com.homa.chat.usecase.exception;

/** Only the customer and the provider of a chat take part in it. */
public final class NotInThisChat extends RuntimeException {

    public NotInThisChat(String message) {
        super(message);
    }
}
