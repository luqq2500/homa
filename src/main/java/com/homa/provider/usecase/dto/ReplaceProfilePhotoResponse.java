package com.homa.provider.usecase.dto;

/** Whether the new photo was verified and now replaces the old one (SETUP-4). */
public record ReplaceProfilePhotoResponse(boolean replaced) {}
