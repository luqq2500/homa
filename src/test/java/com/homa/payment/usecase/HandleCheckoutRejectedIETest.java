package com.homa.payment.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.ie.events.CheckoutRejectedIE;
import com.homa.payment.domain.PaymentStatus;
import com.homa.payment.usecase.exception.PaymentNotFound;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class HandleCheckoutRejectedIETest {

    private final PaymentWorld world = new PaymentWorld();

    @Test
    @Tag("RES-12")
    void meiGetsHerRm220BackStraightAwayWhenHerPaidCheckoutLostTheTime() {
        world.aisyahPays();

        world.checkoutIsRejected();

        assertThat(world.refunds.sent()).containsExactly(new RecordingRefunds.Sent("card-1", PaymentWorld.TOTAL));
        assertThat(world.payment().status()).isEqualTo(PaymentStatus.REFUNDED);
    }

    @Test
    @Tag("RES-12")
    void theSameRejectionToldAgainRefundsOnlyOnce() {
        world.aisyahPays();
        world.checkoutIsRejected();

        world.checkoutRejected.handle(new CheckoutRejectedIE(
                UUID.randomUUID().toString(), world.clock.instant(), PaymentWorld.CHECKOUT, "SLOT_TAKEN"));

        assertThat(world.refunds.sent()).hasSize(1);
    }

    @Test
    @Tag("RES-12")
    void aCheckoutRejectedBeforeAnyMoneyWasHeldRefundsNothing() {
        world.aisyahStartsHerCheckout();

        world.checkoutIsRejected();

        assertThat(world.refunds.sent()).isEmpty();
        assertThat(world.payment().status()).isEqualTo(PaymentStatus.AWAITING_PAYMENT);
    }

    @Test
    @Tag("RES-12")
    void aRejectionForACheckoutHomaNeverHeardOfIsAProblemToLookInto() {
        assertThatThrownBy(world::checkoutIsRejected).isInstanceOf(PaymentNotFound.class);
    }
}
