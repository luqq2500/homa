package com.homa.provider.usecase.dto;

/** The signed-in provider replaces their own photo or the photo of a person on the team. The photo is already uploaded. */
public record ReplaceProfilePhotoRequest(
        String signInProvider, String signInSubject, String personId, String photoKey) {}
