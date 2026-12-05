package com.homa.provider.usecase.dto;

/** The signed-in provider adds the person who finished the identity verification on the provider's phone. */
public record AddHelperRequest(String signInProvider, String signInSubject, String verificationId) {}
