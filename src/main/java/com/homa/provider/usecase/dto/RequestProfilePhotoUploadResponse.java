package com.homa.provider.usecase.dto;

import java.time.Instant;

/** Where to send the photo, and the key to quote when replacing the photo. */
public record RequestProfilePhotoUploadResponse(String key, String uploadUrl, String contentType, Instant expiresAt) {}
