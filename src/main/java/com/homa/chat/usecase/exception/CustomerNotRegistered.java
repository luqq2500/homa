package com.homa.chat.usecase.exception;

/** The signed-in person is not a registered customer, and only a customer starts a chat (CHAT-1). */
public final class CustomerNotRegistered extends RuntimeException {

    public CustomerNotRegistered(String message) {
        super(message);
    }
}
