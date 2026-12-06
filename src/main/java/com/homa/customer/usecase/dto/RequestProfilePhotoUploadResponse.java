package com.homa.customer.usecase.dto;

import java.time.Instant;

/** Where to send the photo, and the key to quote when registering. */
public record RequestProfilePhotoUploadResponse(String key, String uploadUrl, String contentType, Instant expiresAt) {}
