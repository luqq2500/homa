package com.homa.app;

import com.homa.payment.usecase.port.in.PersonalDataExporter;
import com.homa.payment.usecase.SupportExportPaymentData;
import com.homa.payment.infra.event.OutboxPaymentIEPublisher;
import com.homa.payment.infra.event.PaymentEventListeners;
import com.homa.payment.infra.persistent.JdbcLedger;
import com.homa.payment.infra.persistent.JdbcOpenReports;
import com.homa.payment.infra.persistent.JdbcPayments;
import com.homa.payment.infra.persistent.JdbcPayoutAccounts;
import com.homa.payment.infra.persistent.JdbcPayouts;
import com.homa.payment.infra.security.SignedInPayerResolver;
import com.homa.payment.infra.security.VerifiedPaymentConfirmationResolver;
import com.homa.payment.infra.transport.PaymentExceptionHandler;
import com.homa.payment.infra.transport.client.PaymentGatewayClient;
import com.homa.payment.infra.transport.controller.PaymentController;
import com.homa.payment.infra.transport.messaging.PayoutReleaseSchedule;
import com.homa.payment.infra.transport.messaging.TransferRetrySchedule;
import com.homa.payment.usecase.CustomerPayCheckout;
import com.homa.payment.usecase.RecordPaymentConfirmation;
import com.homa.payment.usecase.ReleaseDuePayouts;
import com.homa.payment.usecase.RetryFailedTransfer;
import com.homa.payment.usecase.ie.HandleCheckoutRejectedIE;
import com.homa.payment.usecase.ie.HandleCheckoutStartedIE;
import com.homa.payment.usecase.ie.ExecuteMoneyOutcome;
import com.homa.payment.usecase.ie.HandlePayoutAccountChangedIE;
import com.homa.payment.usecase.ie.HandleReportOpenedIE;
import com.homa.payment.usecase.ie.HandleReportResolvedIE;
import com.homa.payment.usecase.ie.HandleReservationCompletedIE;
import com.homa.payment.usecase.port.in.CheckoutPayer;
import com.homa.payment.usecase.port.in.CheckoutRejectedIEHandler;
import com.homa.payment.usecase.port.in.CheckoutStartedIEHandler;
import com.homa.payment.usecase.port.in.PaymentConfirmationRecorder;
import com.homa.payment.usecase.port.in.PayoutAccountChangedIEHandler;
import com.homa.payment.usecase.port.in.PayoutReleaser;
import com.homa.payment.usecase.port.in.ReportOpenedIEHandler;
import com.homa.payment.usecase.port.in.ReportResolvedIEHandler;
import com.homa.payment.usecase.port.in.ReservationCompletedIEHandler;
import com.homa.payment.usecase.port.in.ReservationEndedIEHandler;
import com.homa.payment.usecase.port.in.TransferRetrier;
import com.homa.payment.usecase.port.out.Ledger;
import com.homa.payment.usecase.port.out.OpenReports;
import com.homa.payment.usecase.port.out.PaymentIEPublisher;
import com.homa.payment.usecase.port.out.PaymentRepository;
import com.homa.payment.usecase.port.out.PayoutAccountRepository;
import com.homa.payment.usecase.port.out.PayoutRepository;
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
 * Wires the Payment context: its stores, the payment gateway, its event publisher, each usecase behind its
 * {@code port/in} interface inside a transaction, the listeners for the events it consumes, the schedules that send
 * payouts and try failed transfers again, and its REST API. The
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
    PayoutRepository payoutRepository(JdbcClient jdbc) {
        return new JdbcPayouts(jdbc);
    }

    @Bean
    PayoutAccountRepository payoutAccountRepository(JdbcClient jdbc) {
        return new JdbcPayoutAccounts(jdbc);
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
            Ledger ledger,
            Clock clock) {
        return transaction.wrap(
                PaymentConfirmationRecorder.class,
                new RecordPaymentConfirmation(payments, gateway, publisher, ledger, clock));
    }

    @Bean
    CheckoutStartedIEHandler checkoutStartedIEHandler(TransactionalUsecases transaction, PaymentRepository payments) {
        return transaction.wrap(CheckoutStartedIEHandler.class, new HandleCheckoutStartedIE(payments));
    }

    @Bean
    CheckoutRejectedIEHandler checkoutRejectedIEHandler(
            TransactionalUsecases transaction,
            PaymentRepository payments,
            PaymentGatewayClient gateway,
            Ledger ledger,
            Clock clock) {
        return transaction.wrap(
                CheckoutRejectedIEHandler.class, new HandleCheckoutRejectedIE(payments, gateway, ledger, clock));
    }

    @Bean
    ReservationEndedIEHandler reservationEndedIEHandler(
            TransactionalUsecases transaction,
            PaymentRepository payments,
            PaymentGatewayClient gateway,
            PayoutRepository payouts,
            OpenReports openReports,
            Ledger ledger,
            Clock clock) {
        return transaction.wrap(
                ReservationEndedIEHandler.class,
                new ExecuteMoneyOutcome(payments, gateway, payouts, openReports, ledger, clock));
    }

    @Bean
    ReservationCompletedIEHandler reservationCompletedIEHandler(
            TransactionalUsecases transaction, PayoutRepository payouts, OpenReports openReports) {
        return transaction.wrap(
                ReservationCompletedIEHandler.class, new HandleReservationCompletedIE(payouts, openReports));
    }

    @Bean
    Ledger ledger(JdbcClient jdbc) {
        return new JdbcLedger(jdbc);
    }

    @Bean
    OpenReports openReports(JdbcClient jdbc) {
        return new JdbcOpenReports(jdbc);
    }

    @Bean
    ReportOpenedIEHandler reportOpenedIEHandler(
            TransactionalUsecases transaction, OpenReports openReports, PayoutRepository payouts) {
        return transaction.wrap(ReportOpenedIEHandler.class, new HandleReportOpenedIE(openReports, payouts));
    }

    @Bean
    ReportResolvedIEHandler reportResolvedIEHandler(
            TransactionalUsecases transaction, OpenReports openReports, PayoutRepository payouts) {
        return transaction.wrap(ReportResolvedIEHandler.class, new HandleReportResolvedIE(openReports, payouts));
    }

    @Bean
    PayoutAccountChangedIEHandler payoutAccountChangedIEHandler(
            TransactionalUsecases transaction, PayoutAccountRepository accounts) {
        return transaction.wrap(PayoutAccountChangedIEHandler.class, new HandlePayoutAccountChangedIE(accounts));
    }

    @Bean
    PayoutReleaser payoutReleaser(
            TransactionalUsecases transaction,
            PayoutRepository payouts,
            PayoutAccountRepository accounts,
            PaymentGatewayClient gateway,
            Ledger ledger,
            Clock clock) {
        return transaction.wrap(
                PayoutReleaser.class, new ReleaseDuePayouts(payouts, accounts, gateway, ledger, clock));
    }

    @Bean
    TransferRetrier transferRetrier(
            TransactionalUsecases transaction,
            PayoutRepository payouts,
            PayoutAccountRepository accounts,
            PaymentGatewayClient gateway,
            Ledger ledger,
            Clock clock) {
        return transaction.wrap(
                TransferRetrier.class, new RetryFailedTransfer(payouts, accounts, gateway, ledger, clock));
    }

    @Bean
    PaymentEventListeners paymentEventListeners(
            ProcessedMessageStore processed,
            CheckoutStartedIEHandler checkoutStarted,
            CheckoutRejectedIEHandler checkoutRejected,
            ReservationEndedIEHandler reservationEnded,
            ReservationCompletedIEHandler reservationCompleted,
            PayoutAccountChangedIEHandler payoutAccountChanged,
            ReportOpenedIEHandler reportOpened,
            ReportResolvedIEHandler reportResolved) {
        return new PaymentEventListeners(
                processed,
                checkoutStarted,
                checkoutRejected,
                reservationEnded,
                reservationCompleted,
                payoutAccountChanged,
                reportOpened,
                reportResolved);
    }

    @Bean
    PayoutReleaseSchedule payoutReleaseSchedule(PayoutReleaser releaser) {
        return new PayoutReleaseSchedule(releaser);
    }

    @Bean
    TransferRetrySchedule transferRetrySchedule(TransferRetrier retrier) {
        return new TransferRetrySchedule(retrier);
    }

    @Bean
    PaymentController paymentController(CheckoutPayer payer, PaymentConfirmationRecorder recorder) {
        return new PaymentController(payer, recorder);
    }

    @Bean
    PaymentExceptionHandler paymentExceptionHandler() {
        return new PaymentExceptionHandler();
    }


    @Bean
    PersonalDataExporter paymentPersonalDataExporter(TransactionalUsecases transaction, PaymentRepository payments) {
        return transaction.wrap(PersonalDataExporter.class, new SupportExportPaymentData(payments));
    }
}
