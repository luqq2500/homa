package com.homa.provider.usecase.dto;

/** The signed-in provider asks to upload one new face photo, of this type and size, for themself or a person on the team. */
public record RequestProfilePhotoUploadRequest(
        String signInProvider, String signInSubject, String personId, String contentType, long sizeBytes) {}
