package com.homa.chat.usecase.dto;

public record MyChatsResponse(java.util.List<MyChatsResponse.Chat> chats) {

    public record Chat(String chatId, String kind, String reservationId, String customerId, String providerId, boolean readOnly) {}
}
