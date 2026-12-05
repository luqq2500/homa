package com.homa.app;

import com.homa.provider.infra.security.SignInTokenVerifier;
import com.homa.provider.infra.security.SignInTokenVerifier.TrustedIssuer;
import com.homa.provider.infra.security.SignedInResolver;
import com.homa.provider.infra.transport.ProviderExceptionHandler;
import com.homa.provider.infra.transport.controller.HomeownerProviderController;
import com.homa.provider.infra.transport.controller.OwnerProviderController;
import com.homa.provider.infra.transport.controller.OwnerTeamController;
import com.homa.provider.infra.transport.controller.SupportIdentityController;
import com.homa.provider.usecase.port.in.CalendarConnector;
import com.homa.provider.usecase.port.in.HelperAdder;
import com.homa.provider.usecase.port.in.HelperDeactivator;
import com.homa.provider.usecase.port.in.HelperReactivator;
import com.homa.provider.usecase.port.in.HelperRemover;
import com.homa.provider.usecase.port.in.IdentityNumberRevealer;
import com.homa.provider.usecase.port.in.OfferingEditor;
import com.homa.provider.usecase.port.in.OwnerHelperJoiner;
import com.homa.provider.usecase.port.in.PayoutAccountChanger;
import com.homa.provider.usecase.port.in.ProfilePhotoReplacer;
import com.homa.provider.usecase.port.in.ProviderFinder;
import com.homa.provider.usecase.port.in.ProviderOnboarder;
import com.homa.provider.usecase.port.in.ProviderPageViewer;
import com.homa.provider.usecase.port.in.WorkingHoursSetter;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.jwk.source.JWKSourceBuilder;
import com.nimbusds.jose.proc.SecurityContext;
import java.net.MalformedURLException;
import java.net.URI;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Wires the Provider context's REST API: the sign-in token check, who counts as Support, and the controllers. A sign-in
 * provider is trusted only when Homa's client ID with it is set, so a deployment that sets none accepts no sign-in.
 */
@Configuration
class ProviderWebConfiguration implements WebMvcConfigurer {

    private final SignedInResolver signedIn;

    ProviderWebConfiguration(SignedInResolver signedIn) {
        this.signedIn = signedIn;
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(signedIn);
    }

    @Bean
    static SignInTokenVerifier signInTokenVerifier(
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

    @Bean
    static SignedInResolver signedInResolver(
            SignInTokenVerifier verifier, @Value("${homa.provider.support-agents:}") List<String> supportAgentEmails) {
        return new SignedInResolver(verifier, new HashSet<>(supportAgentEmails));
    }

    private static JWKSource<SecurityContext> keysAt(String url) {
        try {
            return JWKSourceBuilder.create(URI.create(url).toURL()).build();
        } catch (MalformedURLException e) {
            throw new IllegalStateException("The sign-in keys address is not a URL: " + url, e);
        }
    }

    @Bean
    ProviderExceptionHandler providerExceptionHandler() {
        return new ProviderExceptionHandler();
    }

    @Bean
    OwnerProviderController ownerProviderController(
            ProviderOnboarder onboarder,
            OfferingEditor offerings,
            WorkingHoursSetter workingHours,
            CalendarConnector calendars,
            PayoutAccountChanger payoutAccounts) {
        return new OwnerProviderController(onboarder, offerings, workingHours, calendars, payoutAccounts);
    }

    @Bean
    OwnerTeamController ownerTeamController(
            HelperAdder adder,
            OwnerHelperJoiner joiner,
            HelperDeactivator deactivator,
            HelperReactivator reactivator,
            HelperRemover remover,
            ProfilePhotoReplacer photos) {
        return new OwnerTeamController(adder, joiner, deactivator, reactivator, remover, photos);
    }

    @Bean
    HomeownerProviderController homeownerProviderController(ProviderFinder finder, ProviderPageViewer pages) {
        return new HomeownerProviderController(finder, pages);
    }

    @Bean
    SupportIdentityController supportIdentityController(IdentityNumberRevealer revealer) {
        return new SupportIdentityController(revealer);
    }
}
