package com.homa.app;

import com.homa.shared.security.SignInRejectedHandler;
import com.homa.shared.security.SignInTokenVerifier;
import com.homa.shared.security.SignInTokenVerifier.TrustedIssuer;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.jwk.source.JWKSourceBuilder;
import com.nimbusds.jose.proc.SecurityContext;
import java.net.MalformedURLException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wires the Google and Apple sign-in check that every context's API shares. A sign-in provider is trusted only when
 * Homa's client ID with it is set, so a deployment that sets none accepts no sign-in.
 */
@Configuration
class SecurityConfiguration {

    @Bean
    SignInTokenVerifier signInTokenVerifier(
            @Value("${homa.signin.google.audience:}") String googleAudience,
            @Value("${homa.signin.google.keys-url:https://www.googleapis.com/oauth2/v3/certs}") String googleKeys,
            @Value("${homa.signin.apple.audience:}") String appleAudience,
            @Value("${homa.signin.apple.keys-url:https://appleid.apple.com/auth/keys}") String appleKeys) {
        List<TrustedIssuer> trusted = new ArrayList<>();
        if (!googleAudience.isBlank()) {
            trusted.add(new TrustedIssuer(
                    "GOOGLE", Set.of("https://accounts.google.com", "accounts.google.com"), googleAudience, keysAt(googleKeys)));
        }
        if (!appleAudience.isBlank()) {
            trusted.add(new TrustedIssuer("APPLE", Set.of("https://appleid.apple.com"), appleAudience, keysAt(appleKeys)));
        }
        return new SignInTokenVerifier(trusted);
    }

    private static JWKSource<SecurityContext> keysAt(String url) {
        try {
            return JWKSourceBuilder.create(URI.create(url).toURL()).build();
        } catch (MalformedURLException e) {
            throw new IllegalStateException("The sign-in keys address is not a URL: " + url, e);
        }
    }

    @Bean
    SignInRejectedHandler signInRejectedHandler() {
        return new SignInRejectedHandler();
    }
}
