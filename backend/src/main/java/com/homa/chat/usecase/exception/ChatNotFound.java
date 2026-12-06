package com.homa.chat.usecase.exception;

/** There is no such chat. */
public final class ChatNotFound extends RuntimeException {

    public ChatNotFound(String message) {
        super(message);
    }
}
