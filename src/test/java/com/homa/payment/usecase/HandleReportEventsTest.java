package com.homa.payment.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.kernel.Money;
import com.homa.payment.domain.PayoutStatus;
import com.homa.payment.domain.exception.PaymentRuleViolation;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Kemas Home's RM220 job for Aisyah: a report holds the payout back until Support resolves it. */
class HandleReportEventsTest {

    private final PaymentWorld world = new PaymentWorld();

    private void theJobIsCompletedAndTheProviderHasAVerifiedAccount() {
        world.theCustomerPays();
        world.theProvidersPayoutAccountIs("acct_maybank", true);
        world.theProviderCompletesTheCustomersJob();
    }

    @Test
    @Tag("PAID-2")
    @Tag("PAID-4")
    void reportEventsHoldAndFreeThePayout() {
        theJobIsCompletedAndTheProviderHasAVerifiedAccount();
        world.clockMovesTo(PaymentWorld.PROTECTION_WINDOW_END.minusSeconds(60));

        world.aReportIsOpened("report-1");
        world.clockMovesTo(PaymentWorld.PROTECTION_WINDOW_END);
        assertThat(world.release.release()).isZero();
        assertThat(world.payout().openReports()).isEqualTo(1);

        world.aReportIsResolved("report-1");

        assertThat(world.payout().openReports()).isZero();
        assertThat(world.release.release()).isEqualTo(1);
        assertThat(world.payout().status()).isEqualTo(PayoutStatus.RELEASED);
    }

    @Test
    @Tag("PAID-2")
    void aReportFiledDuringTheJobHoldsThePayoutThatIsMadeWhenTheJobIsCompleted() {
        world.theCustomerPays();
        world.theProvidersPayoutAccountIs("acct_maybank", true);
        world.aReportIsOpened("report-1");

        world.theProviderCompletesTheCustomersJob();

        assertThat(world.payout().openReports()).isEqualTo(1);
        world.clockMovesTo(PaymentWorld.PROTECTION_WINDOW_END);
        assertThat(world.release.release()).isZero();
    }

    @Test
    @Tag("PAID-2")
    void thePayoutWaitsForEveryReportToBeResolved() {
        theJobIsCompletedAndTheProviderHasAVerifiedAccount();
        world.aReportIsOpened("report-1");
        world.aReportIsOpened("report-2");
        world.clockMovesTo(PaymentWorld.PROTECTION_WINDOW_END);

        world.aReportIsResolved("report-1");
        assertThat(world.release.release()).isZero();

        world.aReportIsResolved("report-2");
        assertThat(world.release.release()).isEqualTo(1);
    }

    @Test
    @Tag("PAID-2")
    void aReportToldTwiceHoldsThePayoutOnceAndOneResolvedTwiceFreesItOnce() {
        theJobIsCompletedAndTheProviderHasAVerifiedAccount();

        world.aReportIsOpened("report-1");
        world.aReportIsOpened("report-1");
        assertThat(world.payout().openReports()).isEqualTo(1);

        world.aReportIsResolved("report-1");
        world.aReportIsResolved("report-1");
        assertThat(world.payout().openReports()).isZero();
        assertThat(world.openReports.countFor(new com.homa.payment.domain.ReservationId(PaymentWorld.CHECKOUT))).isZero();
    }

    @Test
    @Tag("PAID-4")
    void aFeeFromACustomerNoShowWaitsForTheReportThatConfirmedIt() {
        world.theCustomerPays();
        world.aReportIsOpened("report-1");

        world.reservationEnds("CANCELLED", Money.ofRinggit(150), Money.ofRinggit(70));

        assertThat(world.payout().earning()).isEqualTo(Money.ofRinggit(70));
        assertThat(world.payout().openReports()).isEqualTo(1);
        world.aReportIsResolved("report-1");
        assertThat(world.payout().openReports()).isZero();
    }

    @Test
    @Tag("REPORT-7")
    @Tag("PAID-2")
    void payoutIsCancelledWhenACompletedReservationIsCancelled() {
        theJobIsCompletedAndTheProviderHasAVerifiedAccount();
        world.aReportIsOpened("report-1");

        world.reservationEnds("CANCELLED", Money.ofRinggit(220), Money.ofSen(0));
        world.aReportIsResolved("report-1");

        assertThat(world.refunds.sent()).containsExactly(new RecordingRefunds.Sent("card-1", PaymentWorld.TOTAL));
        assertThat(world.payout().status()).isEqualTo(PayoutStatus.CANCELLED);
        world.clockMovesTo(PaymentWorld.PROTECTION_WINDOW_END);
        assertThat(world.release.release()).isZero();
        assertThat(world.transfers.attempted()).isEmpty();
    }

    @Test
    @Tag("REPORT-7")
    void aPayoutThatWasAlreadySentIsNotCancelledAndTheRefundIsNotSent() {
        theJobIsCompletedAndTheProviderHasAVerifiedAccount();
        world.clockMovesTo(PaymentWorld.PROTECTION_WINDOW_END);
        world.release.release();

        assertThatThrownBy(() -> world.reservationEnds("CANCELLED", Money.ofRinggit(220), Money.ofSen(0)))
                .isInstanceOf(PaymentRuleViolation.class)
                .hasMessage("A payout that was sent cannot be cancelled");
        assertThat(world.payout().status()).isEqualTo(PayoutStatus.RELEASED);
    }
}
