package com.homa.payment.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.kernel.Money;
import com.homa.payment.domain.exception.PaymentRuleViolation;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class PaymentTest {

    private static final Instant MONDAY_20_00 = Instant.parse("2026-12-07T12:00:00Z");
    private static final String AISYAH = "GOOGLE:google-aisyah";
    private static final PaymentReference CARD = new PaymentReference("card-1");
    private static final PaymentReference BANK = new PaymentReference("bank-1");

    private static Payment aisyahsCheckout() {
        return Payment.expect(new CheckoutId("checkout-1"), AISYAH, Money.ofRinggit(220));
    }

    @Test
    @Tag("PAID-1")
    void aCheckoutWaitsForItsCustomerToPayTheAmountItWasPricedAt() {
        Payment payment = aisyahsCheckout();

        assertThat(payment.status()).isEqualTo(PaymentStatus.AWAITING_PAYMENT);
        assertThat(payment.amount()).isEqualTo(Money.ofRinggit(220));
        assertThat(payment.customerAccount()).isEqualTo(AISYAH);
        assertThat(payment.held()).isFalse();
        assertThat(payment.counted()).isEmpty();
        assertThat(payment.confirmedAt()).isEmpty();
        assertThat(payment.confirmed()).isEmpty();
    }

    @Test
    @Tag("PAID-1")
    void aisyahsPaymentIsHeldFromTheMomentItIsConfirmed() {
        Payment payment = aisyahsCheckout();

        Confirmation confirmation = payment.confirm(CARD, MONDAY_20_00);

        assertThat(confirmation).isEqualTo(Confirmation.COUNTED);
        assertThat(payment.status()).isEqualTo(PaymentStatus.HELD);
        assertThat(payment.held()).isTrue();
        assertThat(payment.counted()).contains(CARD);
        assertThat(payment.confirmedAt()).contains(MONDAY_20_00);
    }

    @Test
    @Tag("RES-13")
    void aisyahsBankPaymentConfirmedAfterHerCardRetryIsToBeRefundedInFullAtOnce() {
        Payment payment = aisyahsCheckout();
        payment.confirm(CARD, MONDAY_20_00.plus(Duration.ofMinutes(4)));

        Confirmation confirmation = payment.confirm(BANK, MONDAY_20_00.plus(Duration.ofMinutes(6)));

        assertThat(confirmation).isEqualTo(Confirmation.REFUND_AT_ONCE);
        assertThat(payment.counted()).contains(CARD);
        assertThat(payment.confirmedAt()).contains(MONDAY_20_00.plus(Duration.ofMinutes(4)));
        assertThat(payment.status()).isEqualTo(PaymentStatus.HELD);
        assertThat(payment.confirmed()).containsExactlyInAnyOrder(CARD, BANK);
    }

    @Test
    @Tag("RES-13")
    void thePaymentProviderTellingHomaAboutTheSamePaymentAgainChangesNothing() {
        Payment payment = aisyahsCheckout();
        payment.confirm(CARD, MONDAY_20_00);
        payment.confirm(BANK, MONDAY_20_00.plusSeconds(60));

        assertThat(payment.confirm(CARD, MONDAY_20_00.plusSeconds(120))).isEqualTo(Confirmation.ALREADY_RECORDED);
        assertThat(payment.confirm(BANK, MONDAY_20_00.plusSeconds(120))).isEqualTo(Confirmation.ALREADY_RECORDED);

        assertThat(payment.counted()).contains(CARD);
        assertThat(payment.confirmedAt()).contains(MONDAY_20_00);
        assertThat(payment.held()).isTrue();
    }

    @Test
    @Tag("RES-13")
    void aPaymentConfirmedAfterTheCheckoutWasRefundedIsRefundedToo() {
        Payment payment = aisyahsCheckout();
        payment.confirm(CARD, MONDAY_20_00);
        payment.refundInFull();

        Confirmation confirmation = payment.confirm(BANK, MONDAY_20_00.plusSeconds(60));

        assertThat(confirmation).isEqualTo(Confirmation.REFUND_AT_ONCE);
        assertThat(payment.status()).isEqualTo(PaymentStatus.REFUNDED);
    }

    @Test
    @Tag("PAID-1")
    void theHeldMoneyGoesBackToAisyahInFullInThePaymentItWasTakenIn() {
        Payment payment = aisyahsCheckout();
        payment.confirm(CARD, MONDAY_20_00);

        Refund refund = payment.refundInFull();

        assertThat(refund.payment()).isEqualTo(CARD);
        assertThat(refund.amount()).isEqualTo(Money.ofRinggit(220));
        assertThat(payment.status()).isEqualTo(PaymentStatus.REFUNDED);
        assertThat(payment.held()).isFalse();
    }

    @Test
    @Tag("PAID-1")
    void moneyThatWasNeverPaidCannotBeRefunded() {
        assertThatThrownBy(() -> aisyahsCheckout().refundInFull())
                .isInstanceOf(PaymentRuleViolation.class)
                .hasMessage("Only a held payment can be refunded. This one is Awaiting payment");
    }

    @Test
    @Tag("PAID-1")
    void moneyThatWasAlreadyRefundedCannotBeRefundedAgain() {
        Payment payment = aisyahsCheckout();
        payment.confirm(CARD, MONDAY_20_00);
        payment.refundInFull();

        assertThatThrownBy(payment::refundInFull)
                .isInstanceOf(PaymentRuleViolation.class)
                .hasMessage("Only a held payment can be refunded. This one is Refunded");
    }

    @Test
    @Tag("PAID-1")
    void aCheckoutThatIsPaidOrRefundedTakesNoMoreAttemptsToPay() {
        Payment held = aisyahsCheckout();
        held.confirm(CARD, MONDAY_20_00);
        Payment refunded = aisyahsCheckout();
        refunded.confirm(CARD, MONDAY_20_00);
        refunded.refundInFull();

        aisyahsCheckout().ensureAwaitingPayment();
        assertThatThrownBy(held::ensureAwaitingPayment)
                .isInstanceOf(PaymentRuleViolation.class)
                .hasMessage("This checkout is not waiting for a payment. It is Held");
        assertThatThrownBy(refunded::ensureAwaitingPayment)
                .isInstanceOf(PaymentRuleViolation.class)
                .hasMessage("This checkout is not waiting for a payment. It is Refunded");
    }

    @Test
    @Tag("PAID-1")
    void aStoredPaymentIsRebuiltAsItWas() {
        Payment payment = Payment.restore(
                new CheckoutId("checkout-1"),
                AISYAH,
                Money.ofRinggit(220),
                PaymentStatus.HELD,
                Set.of(CARD, BANK),
                CARD,
                MONDAY_20_00,
                7);

        assertThat(payment.checkoutId()).isEqualTo(new CheckoutId("checkout-1"));
        assertThat(payment.status()).isEqualTo(PaymentStatus.HELD);
        assertThat(payment.confirmed()).containsExactlyInAnyOrder(CARD, BANK);
        assertThat(payment.counted()).contains(CARD);
        assertThat(payment.confirmedAt()).contains(MONDAY_20_00);
        assertThat(payment.version()).isEqualTo(7);
        assertThat(payment.confirm(BANK, MONDAY_20_00)).isEqualTo(Confirmation.ALREADY_RECORDED);
    }

    @Test
    @Tag("PAID-1")
    void aCheckoutForNothingOrWithoutACustomerIsNotExpected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> Payment.expect(new CheckoutId("checkout-1"), AISYAH, Money.ofSen(0)))
                .withMessage("A checkout to pay is for more than nothing");
        for (String missing : new String[] {null, "", " "}) {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> Payment.expect(new CheckoutId("checkout-1"), missing, Money.ofRinggit(1)))
                    .withMessage("The customer's Google or Apple account is required");
        }
    }

    @Test
    @Tag("PAID-1")
    void aCheckoutAndAPaymentNeedAnIdentifier() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CheckoutId(""))
                .withMessage("The checkout ID is required");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PaymentReference(null))
                .withMessage("The payment reference is required");
    }

    @Test
    @Tag("PAID-1")
    void everyStatusHasTheWordsACustomerReads() {
        assertThat(PaymentStatus.AWAITING_PAYMENT.label()).isEqualTo("Awaiting payment");
        assertThat(PaymentStatus.HELD.label()).isEqualTo("Held");
        assertThat(PaymentStatus.REFUNDED.label()).isEqualTo("Refunded");
    }

    // Refunding some of it

    @Test
    @Tag("PAID-4")
    void aisyahCancelsOnFridayAndGetsRm170BackWhileKemasHomesRm50StaysHeld() {
        Payment payment = aisyahsCheckout();
        payment.confirm(CARD, MONDAY_20_00);

        Refund refund = payment.refund(Money.ofRinggit(170));

        assertThat(refund.payment()).isEqualTo(CARD);
        assertThat(refund.amount()).isEqualTo(Money.ofRinggit(170));
        assertThat(payment.status()).isEqualTo(PaymentStatus.PARTLY_REFUNDED);
        assertThat(payment.held()).isFalse();
    }

    @Test
    @Tag("PAID-4")
    void refundingAllOfItIsAFullRefund() {
        Payment payment = aisyahsCheckout();
        payment.confirm(CARD, MONDAY_20_00);

        Refund refund = payment.refund(Money.ofRinggit(220));

        assertThat(refund.amount()).isEqualTo(Money.ofRinggit(220));
        assertThat(payment.status()).isEqualTo(PaymentStatus.REFUNDED);
    }

    @Test
    @Tag("PAID-4")
    void aRefundIsForMoreThanNothingAndNoMoreThanWasHeld() {
        Payment payment = aisyahsCheckout();
        payment.confirm(CARD, MONDAY_20_00);

        assertThatThrownBy(() -> payment.refund(Money.ofSen(0)))
                .isInstanceOf(PaymentRuleViolation.class)
                .hasMessage("A refund is for more than nothing and no more than the RM220.00 held");
        assertThatThrownBy(() -> payment.refund(Money.ofSen(22_001)))
                .isInstanceOf(PaymentRuleViolation.class)
                .hasMessage("A refund is for more than nothing and no more than the RM220.00 held");
        assertThat(payment.status()).isEqualTo(PaymentStatus.HELD);
    }

    @Test
    @Tag("PAID-4")
    void aPaymentThatWasPartlyRefundedCannotBeRefundedAgain() {
        Payment payment = aisyahsCheckout();
        payment.confirm(CARD, MONDAY_20_00);
        payment.refund(Money.ofRinggit(170));

        assertThatThrownBy(() -> payment.refund(Money.ofRinggit(50)))
                .isInstanceOf(PaymentRuleViolation.class)
                .hasMessage("Only a held payment can be refunded. This one is Partly refunded");
        assertThatThrownBy(payment::refundInFull).isInstanceOf(PaymentRuleViolation.class);
    }
}
