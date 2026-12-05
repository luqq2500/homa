package com.homa.testsupport;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.time.Instant;
import java.util.Date;
import java.util.Map;

/** A stand-in for Google and Apple: it has its own signing key and mints sign-in tokens the way they would. */
public final class TestSignIn {

    public static final String GOOGLE_ISSUER = "https://accounts.google.com";
    public static final String APPLE_ISSUER = "https://appleid.apple.com";
    public static final String CLIENT = "homa-client";

    private final RSAKey key;

    public TestSignIn() {
        try {
            key = new RSAKeyGenerator(2048).keyID("test-key").generate();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The public keys, as the provider would publish them. */
    public JWKSource<SecurityContext> keys() {
        return new ImmutableJWKSet<>(new JWKSet(key.toPublicJWK()));
    }

    /** The same keys as the JSON document a provider serves. */
    public String keysJson() {
        return new JWKSet(key.toPublicJWK()).toString();
    }

    public String google(String subject) {
        return token(GOOGLE_ISSUER, CLIENT, subject, Map.of(), Instant.now().plusSeconds(3600));
    }

    public String googleWithEmail(String subject, String email) {
        return token(
                GOOGLE_ISSUER,
                CLIENT,
                subject,
                Map.of("email", email, "email_verified", true),
                Instant.now().plusSeconds(3600));
    }

    public String apple(String subject) {
        return token(APPLE_ISSUER, CLIENT, subject, Map.of(), Instant.now().plusSeconds(3600));
    }

    public String token(String issuer, String audience, String subject, Map<String, Object> claims, Instant expiresAt) {
        JWTClaimsSet.Builder builder = new JWTClaimsSet.Builder()
                .issuer(issuer)
                .audience(audience)
                .expirationTime(Date.from(expiresAt))
                .issueTime(new Date());
        if (subject != null) {
            builder.subject(subject);
        }
        claims.forEach(builder::claim);
        try {
            SignedJWT jwt = new SignedJWT(
                    new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.getKeyID()).build(), builder.build());
            jwt.sign(new RSASSASigner(key));
            return jwt.serialize();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }
}
