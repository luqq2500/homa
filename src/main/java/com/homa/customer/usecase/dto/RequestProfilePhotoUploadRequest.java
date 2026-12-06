package com.homa.customer.usecase.dto;

/** A signed-in account asks to upload one profile photo of this type and size. */
public record RequestProfilePhotoUploadRequest(String account, String contentType, long sizeBytes) {}
