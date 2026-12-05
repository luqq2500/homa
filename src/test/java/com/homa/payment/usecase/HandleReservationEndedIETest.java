package com.homa.payment.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.kernel.Money;
import com.homa.payment.domain.PaymentStatus;
import com.homa.payment.usecase.exception.RefundNotInFull;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class HandleReservationEndedIETest {

    private final PaymentWorld world = new PaymentWorld();

    @Test
    @Tag("HANDLE-1")
    void aisyahGetsRm220BackWhenKemasHomeDeclines() {
        world.aisyahPays();

        world.reservationEnds("DECLINED", PaymentWorld.TOTAL, Money.ofSen(0));

        assertThat(world.refunds.sent()).containsExactly(new RecordingRefunds.Sent("card-1", PaymentWorld.TOTAL));
        assertThat(world.payment().status()).isEqualTo(PaymentStatus.REFUNDED);
    }

    @Test
    @Tag("CHANGE-2")
    void aisyahGetsRm220BackWhenSheWithdraws() {
        world.aisyahPays();

        world.reservationEnds("WITHDRAWN", PaymentWorld.TOTAL, Money.ofSen(0));

        assertThat(world.refunds.sent()).containsExactly(new RecordingRefunds.Sent("card-1", PaymentWorld.TOTAL));
    }

    @Test
    @Tag("RES-17")
    void aisyahGetsRm220BackWhenTheRequestExpires() {
        world.aisyahPays();

        world.reservationEnds("EXPIRED", PaymentWorld.TOTAL, Money.ofSen(0));

        assertThat(world.refunds.sent()).containsExactly(new RecordingRefunds.Sent("card-1", PaymentWorld.TOTAL));
    }

    @Test
    @Tag("CHANGE-2")
    void theSameEndingToldAgainRefundsOnlyOnce() {
        world.aisyahPays();
        world.reservationEnds("WITHDRAWN", PaymentWorld.TOTAL, Money.ofSen(0));

        world.reservationEnds("WITHDRAWN", PaymentWorld.TOTAL, Money.ofSen(0));

        assertThat(world.refunds.sent()).hasSize(1);
    }

    @Test
    @Tag("CHANGE-2")
    void aRefundOfLessThanTheWholePaymentIsNotCarriedOutYet() {
        world.aisyahPays();

        assertThatThrownBy(() -> world.reservationEnds("CANCELLED", Money.ofRinggit(170), Money.ofRinggit(50)))
                .isInstanceOf(RefundNotInFull.class);
        assertThat(world.refunds.sent()).isEmpty();
        assertThat(world.payment().status()).isEqualTo(PaymentStatus.HELD);
    }
}
