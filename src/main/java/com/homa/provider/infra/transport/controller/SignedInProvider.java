package com.homa.provider.infra.transport.controller;

/** The provider who made the request, as the sign-in token proved: GOOGLE or APPLE, and the account's subject. */
public record SignedInProvider(String signInProvider, String signInSubject) {}
