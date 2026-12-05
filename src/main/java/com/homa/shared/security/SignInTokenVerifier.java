package com.homa.shared.security;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.BadJOSEException;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.nimbusds.jwt.proc.DefaultJWTClaimsVerifier;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;
import java.text.ParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Checks a Google or Apple sign-in token: it is signed by the provider's key, was issued by the provider for Homa's
 * own client, and has not expired. The token's issuer says which provider the person signed in with (SETUP-9).
 */
public final class SignInTokenVerifier {

    /** A sign-in provider Homa trusts: its name, the issuers it signs as, Homa's client with it, and its keys. */
    public record TrustedIssuer(String provider, Set<String> issuers, String audience, JWKSource<SecurityContext> keys) {}

    private static final String BEARER = "Bearer ";

    private final Map<String, TrustedIssuer> byIssuer = new HashMap<>();

    public SignInTokenVerifier(List<TrustedIssuer> trusted) {
        for (TrustedIssuer issuer : trusted) {
            for (String name : issuer.issuers()) {
                byIssuer.put(name, issuer);
            }
        }
    }

    /** Checks the token in an {@code Authorization: Bearer ...} header. A missing or different header is rejected. */
    public VerifiedSignIn verifyBearer(String authorization) {
        if (authorization == null || !authorization.regionMatches(true, 0, BEARER, 0, BEARER.length())) {
            throw new SignInRejected("Sign in with Google or Apple to continue");
        }
        return verify(authorization.substring(BEARER.length()).trim());
    }

    public VerifiedSignIn verify(String token) {
        try {
            SignedJWT jwt = SignedJWT.parse(token);
            String issuer = jwt.getJWTClaimsSet().getIssuer();
            TrustedIssuer trusted = byIssuer.get(issuer);
            if (trusted == null) {
                throw new SignInRejected("The sign-in token is not from Google or Apple");
            }
            JWTClaimsSet claims = processorFor(trusted, issuer).process(jwt, null);
            return new VerifiedSignIn(trusted.provider(), claims.getSubject(), verifiedEmailOf(claims));
        } catch (ParseException | BadJOSEException | JOSEException e) {
            throw new SignInRejected("The sign-in token is not valid", e);
        }
    }

    private static DefaultJWTProcessor<SecurityContext> processorFor(TrustedIssuer trusted, String issuer) {
        DefaultJWTProcessor<SecurityContext> processor = new DefaultJWTProcessor<>();
        processor.setJWSKeySelector(new JWSVerificationKeySelector<>(JWSAlgorithm.RS256, trusted.keys()));
        processor.setJWTClaimsSetVerifier(new DefaultJWTClaimsVerifier<>(
                trusted.audience(), new JWTClaimsSet.Builder().issuer(issuer).build(), Set.of("sub", "exp", "iss")));
        return processor;
    }

    private static String verifiedEmailOf(JWTClaimsSet claims) throws ParseException {
        Object verified = claims.getClaim("email_verified");
        boolean vouched = Boolean.TRUE.equals(verified) || "true".equals(verified);
        return vouched ? claims.getStringClaim("email") : null;
    }
}
