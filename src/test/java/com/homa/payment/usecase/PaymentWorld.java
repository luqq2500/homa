package com.homa.payment.usecase;

import com.homa.ie.events.CheckoutRejectedIE;
import com.homa.ie.events.CheckoutStartedIE;
import com.homa.ie.events.PayoutAccountChangedIE;
import com.homa.ie.events.ReservationCompletedIE;
import com.homa.ie.events.ReservationEndedIE;
import com.homa.kernel.Money;
import com.homa.payment.domain.CheckoutId;
import com.homa.payment.domain.Payment;
import com.homa.payment.domain.Payout;
import com.homa.payment.domain.ReservationId;
import com.homa.payment.usecase.dto.RecordPaymentConfirmationRequest;
import com.homa.payment.usecase.ie.HandleCheckoutRejectedIE;
import com.homa.payment.usecase.ie.HandleCheckoutStartedIE;
import com.homa.payment.usecase.ie.ExecuteMoneyOutcome;
import com.homa.payment.usecase.ie.HandlePayoutAccountChangedIE;
import com.homa.payment.usecase.ie.HandleReportOpenedIE;
import com.homa.payment.usecase.ie.HandleReportResolvedIE;
import com.homa.payment.usecase.ie.HandleReservationCompletedIE;
import com.homa.testsupport.SettableClock;
import java.time.Instant;
import java.util.UUID;

/** Everything the Payment usecases are tested against: Aisyah's RM220 checkout, the clock at Monday 20:00, and in-memory stores. */
final class PaymentWorld {

    static final String AISYAH = "GOOGLE:google-aisyah";
    static final String CHECKOUT = "checkout-1";
    static final String KEMAS_HOME = "kemas-home";
    static final Money TOTAL = Money.ofRinggit(220);
    /** Sunday 13 December 2026, 14:00 in Malaysia: a day after the job of Saturday 10:00 to 14:00. */
    static final Instant PROTECTION_WINDOW_END = Instant.parse("2026-12-13T06:00:00Z");

    final SettableClock clock = SettableClock.atStart();
    final InMemoryPayments payments = new InMemoryPayments();
    final StubPaymentGateway gateway = new StubPaymentGateway();
    final RecordingRefunds refunds = new RecordingRefunds();
    final RecordingPaymentIEPublisher publisher = new RecordingPaymentIEPublisher();
    final InMemoryPayouts payouts = new InMemoryPayouts();
    final InMemoryOpenReports openReports = new InMemoryOpenReports();
    final InMemoryPayoutAccounts accounts = new InMemoryPayoutAccounts();
    final InMemoryLedger ledger = new InMemoryLedger();
    final ScriptedTransfers transfers = new ScriptedTransfers();

    final HandleCheckoutStartedIE checkoutStarted = new HandleCheckoutStartedIE(payments);
    final CustomerPayCheckout pay = new CustomerPayCheckout(payments, gateway);
    final RecordPaymentConfirmation record = new RecordPaymentConfirmation(payments, refunds, publisher, ledger, clock);
    final HandleCheckoutRejectedIE checkoutRejected = new HandleCheckoutRejectedIE(payments, refunds, ledger, clock);
    final ExecuteMoneyOutcome reservationEnded = new ExecuteMoneyOutcome(payments, refunds, payouts, openReports, ledger, clock);
    final HandleReservationCompletedIE reservationCompleted = new HandleReservationCompletedIE(payouts, openReports);
    final HandleReportOpenedIE reportOpened = new HandleReportOpenedIE(openReports, payouts);
    final HandleReportResolvedIE reportResolved = new HandleReportResolvedIE(openReports, payouts);
    final HandlePayoutAccountChangedIE payoutAccountChanged = new HandlePayoutAccountChangedIE(accounts);
    final ReleaseDuePayouts release = new ReleaseDuePayouts(payouts, accounts, transfers, ledger, clock);
    final RetryFailedTransfer retry = new RetryFailedTransfer(payouts, accounts, transfers, ledger, clock);

    /** Aisyah's checkout of RM220 started. */
    void theCustomerStartsHerCheckout() {
        checkoutStarted.handle(new CheckoutStartedIE(
                UUID.randomUUID().toString(), clock.instant(), CHECKOUT, "aisyah-1", AISYAH, TOTAL));
    }

    /** The payment provider confirms the payment {@code reference} of Aisyah's checkout, now. */
    void paymentIsConfirmed(String reference) {
        record.record(new RecordPaymentConfirmationRequest(reference, CHECKOUT, clock.instant()));
    }

    /** Aisyah starts her checkout and her card payment is confirmed. */
    void theCustomerPays() {
        theCustomerStartsHerCheckout();
        paymentIsConfirmed("card-1");
    }

    void checkoutIsRejected() {
        checkoutRejected.handle(
                new CheckoutRejectedIE(UUID.randomUUID().toString(), clock.instant(), CHECKOUT, "SLOT_TAKEN"));
    }

    void reservationEnds(String status, Money customerRefund, Money providerEarning) {
        reservationEnded.handle(new ReservationEndedIE(
                UUID.randomUUID().toString(),
                clock.instant(),
                CHECKOUT,
                "aisyah-1",
                KEMAS_HOME,
                status,
                status.equals("CANCELLED") ? "CUSTOMER_CANCELLED" : null,
                customerRefund,
                providerEarning,
                PROTECTION_WINDOW_END,
                true));
    }

    /** Kemas Home's job was marked Completed: it earned {@code earning}, and the Protection Window ends on Sunday at 14:00. */
    void theProviderCompletesTheJob(Money earning) {
        reservationCompleted.handle(new ReservationCompletedIE(
                UUID.randomUUID().toString(),
                clock.instant(),
                CHECKOUT,
                "aisyah-1",
                "GOOGLE:google-customer",
                KEMAS_HOME,
                "GOOGLE:google-provider",
                earning,
                PROTECTION_WINDOW_END));
    }

    /** Aisyah's reservation was completed, and Kemas Home earned the whole RM220. */
    void theProviderCompletesTheCustomersJob() {
        theProviderCompletesTheJob(TOTAL);
    }

    /** Support announces report {@code reportId} about Aisyah's reservation, now. */
    void aReportIsOpened(String reportId) {
        reportOpened.handle(new com.homa.ie.events.ReportOpenedIE(
                UUID.randomUUID().toString(), clock.instant(), reportId, CHECKOUT));
    }

    /** Support announces that report {@code reportId} is resolved, now. */
    void aReportIsResolved(String reportId) {
        reportResolved.handle(new com.homa.ie.events.ReportResolvedIE(
                UUID.randomUUID().toString(), clock.instant(), reportId, CHECKOUT));
    }

    /** The Provider context says Kemas Home's payout account is {@code reference}, verified or not, as of now. */
    void theProvidersPayoutAccountIs(String reference, boolean verified) {
        payoutAccountChanged.handle(
                new PayoutAccountChangedIE(UUID.randomUUID().toString(), clock.instant(), KEMAS_HOME, reference, verified));
    }

    /** The clock moves to {@code at}. */
    void clockMovesTo(Instant at) {
        clock.advance(java.time.Duration.between(clock.instant(), at));
    }

    Payout payout() {
        return payouts.find(new ReservationId(CHECKOUT)).orElseThrow();
    }

    Payment payment() {
        return payments.find(new CheckoutId(CHECKOUT)).orElseThrow();
    }
}
