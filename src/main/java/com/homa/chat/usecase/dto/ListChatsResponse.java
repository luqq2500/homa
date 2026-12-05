package com.homa.chat.usecase.dto;

import java.time.Instant;
import java.util.List;

/** The chats of one person, the latest message first and chats without a message last. */
public record ListChatsResponse(List<Entry> chats, String reminder) {

    /** {@code reservationId} and {@code lastMessageAt} are null for an Enquiry and for a chat without a message. */
    public record Entry(String chatId, String kind, String reservationId, boolean open, Instant lastMessageAt) {}
}
