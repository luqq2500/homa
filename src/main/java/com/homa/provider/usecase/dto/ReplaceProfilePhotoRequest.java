package com.homa.provider.usecase.dto;

/** The signed-in owner replaces the photo of the owner or of a person on the team. The photo is already uploaded. */
public record ReplaceProfilePhotoRequest(
        String signInProvider, String signInSubject, String personId, String photoKey) {}
