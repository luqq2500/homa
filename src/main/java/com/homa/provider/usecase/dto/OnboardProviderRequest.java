package com.homa.provider.usecase.dto;

/** The owner signed in with Google or Apple, finished the identity verification, and names the provider. */
public record OnboardProviderRequest(
        String signInProvider, String signInSubject, String providerName, String verificationId) {}
