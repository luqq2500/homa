package com.homa.chat.usecase.dto;

public record MessagesResponse(String kind, boolean readOnly, String reminder, java.util.List<MessagesResponse.Message> messages) {

    public record Message(String messageId, String sender, String text, String mediaId, java.time.Instant sentAt) {}
}
