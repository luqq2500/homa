package com.homa.shared.security;

/**
 * Who a valid sign-in token says is calling. {@code provider} is GOOGLE or APPLE. {@code verifiedEmail} is the
 * account's email only when the sign-in provider vouches for it, otherwise null.
 */
public record VerifiedSignIn(String provider, String subject, String verifiedEmail) {

    /**
     * The one string that names this Google or Apple account everywhere in Homa, such as {@code GOOGLE:1234}. A
     * context that keeps who an account belongs to keeps this, so it never needs another context's model.
     */
    public String accountKey() {
        return provider + ":" + subject;
    }
}
