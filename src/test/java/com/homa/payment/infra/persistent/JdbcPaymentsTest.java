package com.homa.payment.infra.persistent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.kernel.Money;
import com.homa.payment.domain.CheckoutId;
import com.homa.payment.domain.Payment;
import com.homa.payment.domain.PaymentReference;
import com.homa.payment.domain.PaymentStatus;
import com.homa.shared.persistence.ConcurrentChange;
import com.homa.testsupport.PostgresTestDatabase;
import java.time.Instant;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

/** What Payment keeps in Postgres, and how two confirmations that race are told apart. */
class JdbcPaymentsTest {

    private static final Instant MONDAY_20_00 = Instant.parse("2026-12-07T12:00:00Z");
    private static final CheckoutId CHECKOUT = new CheckoutId("checkout-1");
    private static final PaymentReference CARD = new PaymentReference("card-1");
    private static final PaymentReference BANK = new PaymentReference("bank-1");

    private final JdbcClient jdbc = JdbcClient.create(PostgresTestDatabase.freshMigratedSchema());
    private final JdbcPayments payments = new JdbcPayments(jdbc);

    private static Payment aisyahsCheckout() {
        return Payment.expect(CHECKOUT, "GOOGLE:google-aisyah", Money.ofRinggit(220));
    }

    @Test
    @Tag("PAID-1")
    void aCheckoutWaitingForPaymentComesBackAsExpected() {
        payments.save(aisyahsCheckout());

        Payment found = payments.find(CHECKOUT).orElseThrow();

        assertThat(found.status()).isEqualTo(PaymentStatus.AWAITING_PAYMENT);
        assertThat(found.amount()).isEqualTo(Money.ofRinggit(220));
        assertThat(found.customerAccount()).isEqualTo("GOOGLE:google-aisyah");
        assertThat(found.counted()).isEmpty();
        assertThat(found.confirmedAt()).isEmpty();
        assertThat(found.confirmed()).isEmpty();
        assertThat(found.version()).isEqualTo(1);
    }

    @Test
    @Tag("PAID-1")
    void aCheckoutThatWasNeverStartedHasNoPayment() {
        assertThat(payments.find(CHECKOUT)).isEmpty();
    }

    @Test
    @Tag("PAID-1")
    void everyRepositoryRoundTripsItsAggregate() {
        payments.save(aisyahsCheckout());
        Payment loaded = payments.find(CHECKOUT).orElseThrow();
        loaded.confirm(CARD, MONDAY_20_00);
        payments.save(loaded);

        Payment found = payments.find(CHECKOUT).orElseThrow();

        assertThat(found.status()).isEqualTo(PaymentStatus.HELD);
        assertThat(found.counted()).contains(CARD);
        assertThat(found.confirmedAt()).contains(MONDAY_20_00);
        assertThat(found.confirmed()).containsExactly(CARD);
        assertThat(found.version()).isEqualTo(2);
    }

    @Test
    @Tag("RES-13")
    void everyPaymentTheProviderConfirmedIsKeptSoARepeatedOneIsRecognised() {
        payments.save(aisyahsCheckout());
        Payment loaded = payments.find(CHECKOUT).orElseThrow();
        loaded.confirm(CARD, MONDAY_20_00);
        loaded.confirm(BANK, MONDAY_20_00.plusSeconds(120));
        payments.save(loaded);

        Payment found = payments.find(CHECKOUT).orElseThrow();

        assertThat(found.confirmed()).containsExactlyInAnyOrder(CARD, BANK);
        assertThat(found.counted()).contains(CARD);
        assertThat(jdbc.sql("SELECT count(*) FROM payment_confirmation").query(Integer.class).single()).isEqualTo(2);
    }

    @Test
    @Tag("PAID-1")
    void aRefundedPaymentComesBackRefunded() {
        payments.save(aisyahsCheckout());
        Payment loaded = payments.find(CHECKOUT).orElseThrow();
        loaded.confirm(CARD, MONDAY_20_00);
        loaded.refundInFull();
        payments.save(loaded);

        assertThat(payments.find(CHECKOUT).orElseThrow().status()).isEqualTo(PaymentStatus.REFUNDED);
    }

    @Test
    @Tag("RES-13")
    void whenTwoPaymentsAreConfirmedTogetherTheSecondSaveFindsTheFirstWasRecorded() {
        payments.save(aisyahsCheckout());
        Payment cardsView = payments.find(CHECKOUT).orElseThrow();
        Payment banksView = payments.find(CHECKOUT).orElseThrow();
        cardsView.confirm(CARD, MONDAY_20_00);
        banksView.confirm(BANK, MONDAY_20_00);

        payments.save(cardsView);

        assertThatThrownBy(() -> payments.save(banksView)).isInstanceOf(ConcurrentChange.class);
        assertThat(payments.find(CHECKOUT).orElseThrow().counted()).contains(CARD);
        assertThat(jdbc.sql("SELECT count(*) FROM payment_confirmation").query(Integer.class).single()).isEqualTo(1);
    }

    @Test
    @Tag("PAID-1")
    void aCheckoutStartedTwiceTogetherIsTheSecondOnesLoss() {
        payments.save(aisyahsCheckout());

        assertThatThrownBy(() -> payments.save(aisyahsCheckout())).isInstanceOf(ConcurrentChange.class);
    }

    @Test
    void aCustomersPaymentsAreFoundByTheirAccountOldestCheckoutFirst() {
        payments.save(Payment.expect(new CheckoutId("checkout-2"), "GOOGLE:google-aisyah", Money.ofRinggit(80)));
        payments.save(aisyahsCheckout());
        payments.save(Payment.expect(new CheckoutId("checkout-3"), "GOOGLE:google-mei", Money.ofRinggit(60)));

        assertThat(payments.findOfCustomer("GOOGLE:google-aisyah"))
                .extracting(payment -> payment.checkoutId().value())
                .containsExactly("checkout-1", "checkout-2");
        assertThat(payments.findOfCustomer("GOOGLE:google-nobody")).isEmpty();
    }
}
