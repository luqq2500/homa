package com.homa.chat.domain.exception;

/** A rule of chats was broken. The message says which, in words a customer or a provider can read. */
public class ChatRuleViolation extends RuntimeException {

    public ChatRuleViolation(String message) {
        super(message);
    }
}
