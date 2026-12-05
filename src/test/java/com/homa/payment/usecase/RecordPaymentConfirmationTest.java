package com.homa.payment.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.ie.events.PaymentConfirmedIE;
import com.homa.payment.domain.PaymentReference;
import com.homa.payment.domain.PaymentStatus;
import com.homa.payment.usecase.dto.RecordPaymentConfirmationRequest;
import com.homa.payment.usecase.exception.PaymentNotFound;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class RecordPaymentConfirmationTest {

    private final PaymentWorld world = new PaymentWorld();

    @Test
    @Tag("PAID-1")
    void theCustomersRm220IsHeldFromMondayTwentyHundredWhenHerPaymentIsConfirmed() {
        world.theCustomerStartsHerCheckout();

        world.paymentIsConfirmed("card-1");

        assertThat(world.payment().status()).isEqualTo(PaymentStatus.HELD);
        assertThat(world.payment().counted()).contains(new PaymentReference("card-1"));
        assertThat(world.payment().confirmedAt()).contains(world.clock.instant());
        assertThat(world.refunds.sent()).isEmpty();
    }

    @Test
    @Tag("PAID-1")
    void theMoneyHeldIsWrittenToTheLedgerOnceAndAnExtraPaymentRefundedIsToo() {
        world.theCustomerStartsHerCheckout();

        world.paymentIsConfirmed("card-1");
        world.paymentIsConfirmed("card-1");
        world.paymentIsConfirmed("bank-1");

        assertThat(world.ledger.lines())
                .extracting(line -> line.kind() + ":" + line.amount().sen())
                .containsExactly("PAYMENT_HELD:22000", "REFUND_SENT:22000");
        assertThat(world.ledger.lines()).allSatisfy(line -> {
            assertThat(line.reservationId().value()).isEqualTo(PaymentWorld.CHECKOUT);
            assertThat(line.recordedAt()).isEqualTo(world.clock.instant());
        });
    }

    @Test
    @Tag("RES-8")
    void reservationIsToldThatTheCheckoutWasPaidAndWhen() {
        world.theCustomerStartsHerCheckout();
        Instant confirmedAt = world.clock.instant().minusSeconds(5);

        world.record.record(new RecordPaymentConfirmationRequest("card-1", PaymentWorld.CHECKOUT, confirmedAt));

        assertThat(world.publisher.published()).hasSize(1);
        PaymentConfirmedIE event = (PaymentConfirmedIE) world.publisher.published().get(0);
        assertThat(event.checkoutId()).isEqualTo(PaymentWorld.CHECKOUT);
        assertThat(event.confirmedAt()).isEqualTo(confirmedAt);
        assertThat(event.occurredAt()).isEqualTo(world.clock.instant());
        assertThat(event.eventId()).isNotBlank();
    }

    @Test
    @Tag("RES-13")
    void theCustomersBankPaymentConfirmedAfterHerCardRetryIsRefundedInFullAtOnce() {
        world.theCustomerStartsHerCheckout();
        world.clock.advance(Duration.ofMinutes(4));
        world.paymentIsConfirmed("card-1");
        world.clock.advance(Duration.ofMinutes(2));

        world.paymentIsConfirmed("bank-1");

        assertThat(world.refunds.sent())
                .containsExactly(new RecordingRefunds.Sent("bank-1", PaymentWorld.TOTAL));
        assertThat(world.payment().counted()).contains(new PaymentReference("card-1"));
        assertThat(world.payment().status()).isEqualTo(PaymentStatus.HELD);
    }

    @Test
    @Tag("RES-13")
    void reservationIsToldOnlyOnceThatTheCheckoutWasPaid() {
        world.theCustomerStartsHerCheckout();
        world.paymentIsConfirmed("card-1");
        world.paymentIsConfirmed("bank-1");

        assertThat(world.publisher.published()).hasSize(1);
    }

    @Test
    @Tag("RES-13")
    void duplicateWebhookIsNotASecondPayment() {
        world.theCustomerStartsHerCheckout();
        world.paymentIsConfirmed("card-1");
        world.paymentIsConfirmed("bank-1");

        world.paymentIsConfirmed("card-1");
        world.paymentIsConfirmed("bank-1");

        assertThat(world.refunds.sent()).hasSize(1);
        assertThat(world.publisher.published()).hasSize(1);
        assertThat(world.payment().status()).isEqualTo(PaymentStatus.HELD);
    }

    @Test
    @Tag("PAID-1")
    void aConfirmationForACheckoutHomaNeverHeardOfIsAProblemToLookInto() {
        assertThatThrownBy(() -> world.paymentIsConfirmed("card-1"))
                .isInstanceOf(PaymentNotFound.class)
                .hasMessage("There is no checkout checkout-1");
        assertThat(world.publisher.published()).isEmpty();
    }
}
