package com.homa.chat.usecase.dto;

public record SupportChatReadResponse(java.util.List<SupportChatReadResponse.Message> messages) {

    public record Message(String messageId, String sender, String text, String mediaId, java.time.Instant sentAt) {}
}
