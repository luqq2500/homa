package com.homa.app;

import com.homa.payment.infra.event.OutboxPaymentIEPublisher;
import com.homa.payment.infra.event.PaymentEventListeners;
import com.homa.payment.infra.persistent.JdbcPayments;
import com.homa.payment.infra.security.SignedInPayerResolver;
import com.homa.payment.infra.security.VerifiedPaymentConfirmationResolver;
import com.homa.payment.infra.transport.PaymentExceptionHandler;
import com.homa.payment.infra.transport.client.PaymentGatewayClient;
import com.homa.payment.infra.transport.controller.PaymentController;
import com.homa.payment.usecase.CustomerPayCheckout;
import com.homa.payment.usecase.RecordPaymentConfirmation;
import com.homa.payment.usecase.ie.HandleCheckoutRejectedIE;
import com.homa.payment.usecase.ie.HandleCheckoutStartedIE;
import com.homa.payment.usecase.ie.HandleReservationEndedIE;
import com.homa.payment.usecase.port.in.CheckoutPayer;
import com.homa.payment.usecase.port.in.CheckoutRejectedIEHandler;
import com.homa.payment.usecase.port.in.CheckoutStartedIEHandler;
import com.homa.payment.usecase.port.in.PaymentConfirmationRecorder;
import com.homa.payment.usecase.port.in.ReservationEndedIEHandler;
import com.homa.payment.usecase.port.out.PaymentIEPublisher;
import com.homa.payment.usecase.port.out.PaymentRepository;
import com.homa.shared.outbox.OutboxPublisher;
import com.homa.shared.outbox.ProcessedMessageStore;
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
 * Wires the Payment context: its store, the payment gateway, its event publisher, each usecase behind its
 * {@code port/in} interface inside a transaction, the listeners for the events it consumes, and its REST API. The
 * secret the payment provider signs its confirmations with comes from outside; without it no confirmation is accepted.
 */
@Configuration
class PaymentConfiguration implements WebMvcConfigurer {

    private final SignedInPayerResolver signedIn;
    private final VerifiedPaymentConfirmationResolver confirmations;

    PaymentConfiguration(SignedInPayerResolver signedIn, VerifiedPaymentConfirmationResolver confirmations) {
        this.signedIn = signedIn;
        this.confirmations = confirmations;
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(signedIn);
        resolvers.add(confirmations);
    }

    @Bean
    static SignedInPayerResolver signedInPayerResolver(SignInTokenVerifier verifier) {
        return new SignedInPayerResolver(verifier);
    }

    @Bean
    static VerifiedPaymentConfirmationResolver verifiedPaymentConfirmationResolver(
            @Value("${homa.payment.webhook-secret:}") String secret) {
        return new VerifiedPaymentConfirmationResolver(secret);
    }

    @Bean
    PaymentRepository paymentRepository(JdbcClient jdbc) {
        return new JdbcPayments(jdbc);
    }

    @Bean
    PaymentGatewayClient paymentGatewayClient(
            @Value("${homa.gateway.payments.url:}") String url, @Value("${homa.gateway.payments.api-key:}") String key) {
        return new PaymentGatewayClient(url, key);
    }

    @Bean
    PaymentIEPublisher paymentIEPublisher(OutboxPublisher outbox) {
        return new OutboxPaymentIEPublisher(outbox);
    }

    @Bean
    CheckoutPayer checkoutPayer(TransactionalUsecases transaction, PaymentRepository payments, PaymentGatewayClient gateway) {
        return transaction.wrap(CheckoutPayer.class, new CustomerPayCheckout(payments, gateway));
    }

    @Bean
    PaymentConfirmationRecorder paymentConfirmationRecorder(
            TransactionalUsecases transaction,
            PaymentRepository payments,
            PaymentGatewayClient gateway,
            PaymentIEPublisher publisher,
            Clock clock) {
        return transaction.wrap(
                PaymentConfirmationRecorder.class,
                new RecordPaymentConfirmation(payments, gateway, publisher, clock));
    }

    @Bean
    CheckoutStartedIEHandler checkoutStartedIEHandler(TransactionalUsecases transaction, PaymentRepository payments) {
        return transaction.wrap(CheckoutStartedIEHandler.class, new HandleCheckoutStartedIE(payments));
    }

    @Bean
    CheckoutRejectedIEHandler checkoutRejectedIEHandler(
            TransactionalUsecases transaction, PaymentRepository payments, PaymentGatewayClient gateway) {
        return transaction.wrap(
                CheckoutRejectedIEHandler.class, new HandleCheckoutRejectedIE(payments, gateway));
    }

    @Bean
    ReservationEndedIEHandler reservationEndedIEHandler(
            TransactionalUsecases transaction, PaymentRepository payments, PaymentGatewayClient gateway) {
        return transaction.wrap(
                ReservationEndedIEHandler.class, new HandleReservationEndedIE(payments, gateway));
    }

    @Bean
    PaymentEventListeners paymentEventListeners(
            ProcessedMessageStore processed,
            CheckoutStartedIEHandler checkoutStarted,
            CheckoutRejectedIEHandler checkoutRejected,
            ReservationEndedIEHandler reservationEnded) {
        return new PaymentEventListeners(processed, checkoutStarted, checkoutRejected, reservationEnded);
    }

    @Bean
    PaymentController paymentController(CheckoutPayer payer, PaymentConfirmationRecorder recorder) {
        return new PaymentController(payer, recorder);
    }

    @Bean
    PaymentExceptionHandler paymentExceptionHandler() {
        return new PaymentExceptionHandler();
    }
}
