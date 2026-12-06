package com.homa.chat.usecase.dto;

import java.time.Instant;

/** Where to send the photo, and the key to quote when posting the message. */
public record RequestChatPhotoUploadResponse(String key, String uploadUrl, String contentType, Instant expiresAt) {}
