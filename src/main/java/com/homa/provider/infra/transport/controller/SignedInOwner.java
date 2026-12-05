package com.homa.provider.infra.transport.controller;

/** The owner who made the request, as the sign-in token proved: GOOGLE or APPLE, and the account's subject. */
public record SignedInOwner(String signInProvider, String signInSubject) {}
