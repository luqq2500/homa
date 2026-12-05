package com.homa.app;

import com.homa.homeowner.infra.event.OutboxHomeownerIEPublisher;
import com.homa.homeowner.infra.persistent.JdbcHomeowners;
import com.homa.homeowner.infra.security.SignedInHomeownerResolver;
import com.homa.homeowner.infra.transport.HomeownerExceptionHandler;
import com.homa.homeowner.infra.transport.controller.HomeownerController;
import com.homa.homeowner.usecase.HomeownerRegister;
import com.homa.homeowner.usecase.port.in.HomeownerRegistrar;
import com.homa.homeowner.usecase.port.out.HomeownerIEPublisher;
import com.homa.homeowner.usecase.port.out.HomeownerRepository;
import com.homa.shared.outbox.OutboxPublisher;
import com.homa.shared.security.SignInTokenVerifier;
import java.time.Clock;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Wires the Homeowner context: its store, its event publisher, registration behind its {@code port/in} interface inside
 * a transaction, and its REST API. The Terms of Service version a homeowner must agree to comes from outside.
 */
@Configuration
class HomeownerConfiguration implements WebMvcConfigurer {

    private final SignedInHomeownerResolver signedIn;

    HomeownerConfiguration(SignedInHomeownerResolver signedIn) {
        this.signedIn = signedIn;
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(signedIn);
    }

    @Bean
    static SignedInHomeownerResolver signedInHomeownerResolver(SignInTokenVerifier verifier) {
        return new SignedInHomeownerResolver(verifier);
    }

    @Bean
    HomeownerRepository homeownerRepository(JdbcClient jdbc) {
        return new JdbcHomeowners(jdbc);
    }

    @Bean
    HomeownerIEPublisher homeownerIEPublisher(OutboxPublisher outbox) {
        return new OutboxHomeownerIEPublisher(outbox);
    }

    @Bean
    HomeownerRegistrar homeownerRegistrar(
            TransactionalUsecases transaction,
            HomeownerRepository homeowners,
            HomeownerIEPublisher publisher,
            Clock clock,
            @Value("${homa.homeowner.terms-version}") String termsVersion) {
        return transaction.wrap(HomeownerRegistrar.class, new HomeownerRegister(homeowners, publisher, clock, termsVersion));
    }

    @Bean
    HomeownerController homeownerController(HomeownerRegistrar registrar) {
        return new HomeownerController(registrar);
    }

    @Bean
    HomeownerExceptionHandler homeownerExceptionHandler() {
        return new HomeownerExceptionHandler();
    }
}
