package com.homa.chat.usecase.dto;

/** {@code photo} is the key of a photo stored elsewhere, or null; a message needs words, a photo or both. */
public record PostMessageRequest(String account, String chatId, String text, String photo) {}
