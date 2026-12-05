package com.homa.provider.usecase.dto;

/** The signed-in owner adds the person who finished the identity verification on the owner's phone. */
public record AddHelperRequest(String signInProvider, String signInSubject, String verificationId) {}
