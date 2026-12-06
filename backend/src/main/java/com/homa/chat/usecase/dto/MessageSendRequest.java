package com.homa.chat.usecase.dto;

public record MessageSendRequest(String chatId, String senderRole, String senderId, String text, String mediaId) {}
