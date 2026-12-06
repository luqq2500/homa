package com.homa.reservation.usecase.dto;

import java.time.Instant;

/**
 * Where to upload the photo: {@code PUT} the file to {@code uploadUrl} with the {@code Content-Type} given, before
 * {@code expiresAt}. Then quote {@code key} when marking the job Completed.
 */
public record RequestAfterPhotoUploadResponse(String key, String uploadUrl, String contentType, Instant expiresAt) {}
