package com.homa.payment.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.kernel.Money;
import com.homa.payment.domain.LedgerEntry;
import com.homa.payment.domain.PaymentStatus;
import com.homa.payment.domain.Payout;
import com.homa.payment.domain.PayoutStatus;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ExecuteMoneyOutcomeTest {

    private final PaymentWorld world = new PaymentWorld();

    @Test
    @Tag("HANDLE-1")
    void theCustomerGetsRm220BackWhenTheProviderDeclines() {
        world.theCustomerPays();

        world.reservationEnds("DECLINED", PaymentWorld.TOTAL, Money.ofSen(0));

        assertThat(world.refunds.sent()).containsExactly(new RecordingRefunds.Sent("card-1", PaymentWorld.TOTAL));
        assertThat(world.payment().status()).isEqualTo(PaymentStatus.REFUNDED);
    }

    @Test
    @Tag("CHANGE-2")
    void theCustomerGetsRm220BackWhenSheWithdraws() {
        world.theCustomerPays();

        world.reservationEnds("WITHDRAWN", PaymentWorld.TOTAL, Money.ofSen(0));

        assertThat(world.refunds.sent()).containsExactly(new RecordingRefunds.Sent("card-1", PaymentWorld.TOTAL));
    }

    @Test
    @Tag("RES-17")
    void theCustomerGetsRm220BackWhenTheRequestExpires() {
        world.theCustomerPays();

        world.reservationEnds("EXPIRED", PaymentWorld.TOTAL, Money.ofSen(0));

        assertThat(world.refunds.sent()).containsExactly(new RecordingRefunds.Sent("card-1", PaymentWorld.TOTAL));
    }

    @Test
    @Tag("CHANGE-2")
    void theSameEndingToldAgainRefundsOnlyOnce() {
        world.theCustomerPays();
        world.reservationEnds("WITHDRAWN", PaymentWorld.TOTAL, Money.ofSen(0));

        world.reservationEnds("WITHDRAWN", PaymentWorld.TOTAL, Money.ofSen(0));

        assertThat(world.refunds.sent()).hasSize(1);
    }

    @Test
    @Tag("HANDLE-1")
    void aRefundInFullMakesNoPayoutBecauseTheProviderEarnedNothing() {
        world.theCustomerPays();

        world.reservationEnds("DECLINED", PaymentWorld.TOTAL, Money.ofSen(0));

        assertThat(world.payouts.count()).isZero();
    }

    @Test
    @Tag("CHANGE-7")
    @Tag("PAID-4")
    void refundIsSentAsSoonAsTheOutcomeArrives() {
        world.theCustomerPays();

        world.reservationEnds("CANCELLED", Money.ofRinggit(170), Money.ofRinggit(50));

        assertThat(world.refunds.sent()).containsExactly(new RecordingRefunds.Sent("card-1", Money.ofRinggit(170)));
        assertThat(world.payment().status()).isEqualTo(PaymentStatus.PARTLY_REFUNDED);
        Payout fee = world.payout();
        assertThat(fee.status()).isEqualTo(PayoutStatus.WAITING);
        assertThat(fee.earning()).isEqualTo(Money.ofRinggit(50));
        assertThat(fee.providerId().value()).isEqualTo(PaymentWorld.KEMAS_HOME);
        assertThat(fee.protectionWindowEnd()).isEqualTo(PaymentWorld.PROTECTION_WINDOW_END);
    }

    @Test
    @Tag("CHANGE-7")
    void everyRefundSentIsWrittenToTheLedgerOnce() {
        world.theCustomerPays();

        world.reservationEnds("CANCELLED", Money.ofRinggit(170), Money.ofRinggit(50));
        world.reservationEnds("CANCELLED", Money.ofRinggit(170), Money.ofRinggit(50));

        assertThat(world.ledger.lines(LedgerEntry.Kind.REFUND_SENT))
                .singleElement()
                .satisfies(line -> assertThat(line.amount()).isEqualTo(Money.ofRinggit(170)));
    }

    @Test
    @Tag("PAID-4")
    void theSameCancellationToldAgainRefundsOnceAndKeepsOnePayout() {
        world.theCustomerPays();
        world.reservationEnds("CANCELLED", Money.ofRinggit(170), Money.ofRinggit(50));

        world.reservationEnds("CANCELLED", Money.ofRinggit(170), Money.ofRinggit(50));

        assertThat(world.refunds.sent()).hasSize(1);
        assertThat(world.payouts.count()).isEqualTo(1);
    }

    @Test
    @Tag("PAID-4")
    void anOutcomeWithNothingToRefundOnlyMakesThePayoutWait() {
        world.theCustomerPays();

        world.reservationEnds("CANCELLED", Money.ofSen(0), PaymentWorld.TOTAL);
        world.reservationEnds("CANCELLED", Money.ofSen(0), PaymentWorld.TOTAL);

        assertThat(world.refunds.sent()).isEmpty();
        assertThat(world.payouts.count()).isEqualTo(1);
        assertThat(world.payout().earning()).isEqualTo(PaymentWorld.TOTAL);
        assertThat(world.payment().status()).isEqualTo(PaymentStatus.HELD);
    }

    @Test
    @Tag("PAID-4")
    void theSameEndingToldAgainDoesNotTakeBackWhatTheWaitingPayoutHasSinceBecome() {
        world.theCustomerPays();
        world.reservationEnds("CANCELLED", Money.ofRinggit(170), Money.ofRinggit(50));
        Payout withAReport = world.payout();
        withAReport.reportOpened();
        world.payouts.save(withAReport);

        world.reservationEnds("CANCELLED", Money.ofRinggit(170), Money.ofRinggit(50));

        assertThat(world.payout().openReports()).isEqualTo(1);
    }
}
