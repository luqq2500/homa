package com.homa.provider.usecase.dto;

/** The provider signed in with Google or Apple, finished the identity verification, and gives the provider a name. */
public record OnboardProviderRequest(
        String signInProvider, String signInSubject, String providerName, String verificationId) {}
