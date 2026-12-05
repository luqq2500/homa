package com.homa.payment.usecase;

import com.homa.ie.events.CheckoutRejectedIE;
import com.homa.ie.events.CheckoutStartedIE;
import com.homa.ie.events.ReservationEndedIE;
import com.homa.kernel.Money;
import com.homa.payment.domain.CheckoutId;
import com.homa.payment.domain.Payment;
import com.homa.payment.usecase.dto.RecordPaymentConfirmationRequest;
import com.homa.payment.usecase.ie.HandleCheckoutRejectedIE;
import com.homa.payment.usecase.ie.HandleCheckoutStartedIE;
import com.homa.payment.usecase.ie.HandleReservationEndedIE;
import com.homa.testsupport.SettableClock;
import java.util.UUID;

/** Everything the Payment usecases are tested against: Aisyah's RM220 checkout, the clock at Monday 20:00, and in-memory stores. */
final class PaymentWorld {

    static final String AISYAH = "GOOGLE:google-aisyah";
    static final String CHECKOUT = "checkout-1";
    static final Money TOTAL = Money.ofRinggit(220);

    final SettableClock clock = SettableClock.atStart();
    final InMemoryPayments payments = new InMemoryPayments();
    final StubPaymentGateway gateway = new StubPaymentGateway();
    final RecordingRefunds refunds = new RecordingRefunds();
    final RecordingPaymentIEPublisher publisher = new RecordingPaymentIEPublisher();

    final HandleCheckoutStartedIE checkoutStarted = new HandleCheckoutStartedIE(payments);
    final CustomerPayCheckout pay = new CustomerPayCheckout(payments, gateway);
    final RecordPaymentConfirmation record = new RecordPaymentConfirmation(payments, refunds, publisher, clock);
    final HandleCheckoutRejectedIE checkoutRejected = new HandleCheckoutRejectedIE(payments, refunds);
    final HandleReservationEndedIE reservationEnded = new HandleReservationEndedIE(payments, refunds);

    /** Aisyah's checkout of RM220 started. */
    void aisyahStartsHerCheckout() {
        checkoutStarted.handle(new CheckoutStartedIE(
                UUID.randomUUID().toString(), clock.instant(), CHECKOUT, "aisyah-1", AISYAH, TOTAL));
    }

    /** The payment provider confirms the payment {@code reference} of Aisyah's checkout, now. */
    void paymentIsConfirmed(String reference) {
        record.record(new RecordPaymentConfirmationRequest(reference, CHECKOUT, clock.instant()));
    }

    /** Aisyah starts her checkout and her card payment is confirmed. */
    void aisyahPays() {
        aisyahStartsHerCheckout();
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
                "kemas-home",
                status,
                customerRefund,
                providerEarning));
    }

    Payment payment() {
        return payments.find(new CheckoutId(CHECKOUT)).orElseThrow();
    }
}
