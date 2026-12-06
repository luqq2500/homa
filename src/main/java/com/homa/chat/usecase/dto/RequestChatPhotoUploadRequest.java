package com.homa.chat.usecase.dto;

/** The customer or the provider of a chat asks to upload one photo of this type and size for a message in it. */
public record RequestChatPhotoUploadRequest(String account, String chatId, String contentType, long sizeBytes) {}
