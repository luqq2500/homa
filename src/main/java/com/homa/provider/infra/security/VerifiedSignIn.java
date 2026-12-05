package com.homa.provider.infra.security;

/**
 * Who a valid sign-in token says is calling. {@code provider} is GOOGLE or APPLE. {@code verifiedEmail} is the
 * account's email only when the sign-in provider vouches for it, otherwise null.
 */
public record VerifiedSignIn(String provider, String subject, String verifiedEmail) {}
