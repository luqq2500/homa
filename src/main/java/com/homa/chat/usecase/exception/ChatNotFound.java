package com.homa.chat.usecase.exception;

/**
 * There is no such chat for the person asking. A chat that belongs to someone else reads the same, so nobody can find
 * out which chats exist.
 */
public final class ChatNotFound extends RuntimeException {

    public ChatNotFound(String message) {
        super(message);
    }
}
