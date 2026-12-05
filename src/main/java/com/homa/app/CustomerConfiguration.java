package com.homa.app;

import com.homa.customer.infra.event.OutboxCustomerIEPublisher;
import com.homa.customer.infra.persistent.JdbcCustomers;
import com.homa.customer.infra.security.SignedInCustomerResolver;
import com.homa.customer.infra.transport.CustomerExceptionHandler;
import com.homa.customer.infra.transport.controller.CustomerController;
import com.homa.customer.usecase.CustomerRegister;
import com.homa.customer.usecase.port.in.CustomerRegistrar;
import com.homa.customer.usecase.port.out.CustomerIEPublisher;
import com.homa.customer.usecase.port.out.CustomerRepository;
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
 * Wires the Customer context: its store, its event publisher, registration behind its {@code port/in} interface inside
 * a transaction, and its REST API. The Terms of Service version a customer must agree to comes from outside.
 */
@Configuration
class CustomerConfiguration implements WebMvcConfigurer {

    private final SignedInCustomerResolver signedIn;

    CustomerConfiguration(SignedInCustomerResolver signedIn) {
        this.signedIn = signedIn;
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(signedIn);
    }

    @Bean
    static SignedInCustomerResolver signedInCustomerResolver(SignInTokenVerifier verifier) {
        return new SignedInCustomerResolver(verifier);
    }

    @Bean
    CustomerRepository customerRepository(JdbcClient jdbc) {
        return new JdbcCustomers(jdbc);
    }

    @Bean
    CustomerIEPublisher customerIEPublisher(OutboxPublisher outbox) {
        return new OutboxCustomerIEPublisher(outbox);
    }

    @Bean
    CustomerRegistrar customerRegistrar(
            TransactionalUsecases transaction,
            CustomerRepository customers,
            CustomerIEPublisher publisher,
            Clock clock,
            @Value("${homa.customer.terms-version}") String termsVersion) {
        return transaction.wrap(CustomerRegistrar.class, new CustomerRegister(customers, publisher, clock, termsVersion));
    }

    @Bean
    CustomerController customerController(CustomerRegistrar registrar) {
        return new CustomerController(registrar);
    }

    @Bean
    CustomerExceptionHandler customerExceptionHandler() {
        return new CustomerExceptionHandler();
    }
}
