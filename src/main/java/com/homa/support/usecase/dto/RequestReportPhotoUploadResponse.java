package com.homa.support.usecase.dto;

import java.time.Instant;

/** Where to send the photo, and the key to quote when filing or answering the report. */
public record RequestReportPhotoUploadResponse(String key, String uploadUrl, String contentType, Instant expiresAt) {}
