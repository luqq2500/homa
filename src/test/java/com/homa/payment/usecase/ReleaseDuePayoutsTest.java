package com.homa.payment.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.kernel.Money;
import com.homa.payment.domain.LedgerEntry;
import com.homa.payment.domain.PayoutStatus;
import com.homa.payment.domain.ReservationId;
import com.homa.payment.usecase.ScriptedTransfers.Transfer;
import java.time.Duration;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Kemas Home's RM220 job for Aisyah: the Protection Window ends on Sunday at 14:00. */
class ReleaseDuePayoutsTest {

    private final PaymentWorld world = new PaymentWorld();

    private void theCustomersJobIsCompletedAndTheProviderHasAVerifiedAccount() {
        world.theCustomerPays();
        world.theProvidersPayoutAccountIs("acct_maybank", true);
        world.theProviderCompletesTheCustomersJob();
    }

    @Test
    @Tag("PAID-2")
    @Tag("PAID-3")
    void anRm220JobPaysTheProviderRm185Point90AfterSundayFourteenHundred() {
        theCustomersJobIsCompletedAndTheProviderHasAVerifiedAccount();

        world.clockMovesTo(PaymentWorld.PROTECTION_WINDOW_END.minusSeconds(1));
        assertThat(world.release.release()).isZero();
        assertThat(world.transfers.attempted()).isEmpty();

        world.clockMovesTo(PaymentWorld.PROTECTION_WINDOW_END);
        assertThat(world.release.release()).isEqualTo(1);

        assertThat(world.transfers.sent())
                .containsExactly(new Transfer(PaymentWorld.CHECKOUT, "acct_maybank", Money.ofSen(18_590)));
        assertThat(world.payout().status()).isEqualTo(PayoutStatus.RELEASED);
    }

    @Test
    @Tag("PAID-2")
    void releaseJobTransfersEveryDuePayout() {
        theCustomersJobIsCompletedAndTheProviderHasAVerifiedAccount();

        world.clockMovesTo(PaymentWorld.PROTECTION_WINDOW_END);
        world.release.release();

        assertThat(world.transfers.sent())
                .containsExactly(new Transfer(PaymentWorld.CHECKOUT, "acct_maybank", Money.ofSen(18_590)));
        assertThat(world.ledger.lines(LedgerEntry.Kind.PAYOUT_SENT))
                .singleElement()
                .satisfies(line -> {
                    assertThat(line.reservationId()).isEqualTo(new ReservationId(PaymentWorld.CHECKOUT));
                    assertThat(line.amount()).isEqualTo(Money.ofSen(18_590));
                    assertThat(line.recordedAt()).isEqualTo(PaymentWorld.PROTECTION_WINDOW_END);
                    assertThat(line.id()).isNotBlank();
                });
    }

    @Test
    @Tag("PAID-2")
    void aTransferThatFailsLeavesNoLedgerLineUntilItIsSent() {
        theCustomersJobIsCompletedAndTheProviderHasAVerifiedAccount();
        world.transfers.bounceTheNext(1);

        world.clockMovesTo(PaymentWorld.PROTECTION_WINDOW_END);
        world.release.release();
        assertThat(world.ledger.lines(LedgerEntry.Kind.PAYOUT_SENT)).isEmpty();

        world.retry.retry();
        assertThat(world.ledger.lines(LedgerEntry.Kind.PAYOUT_SENT)).hasSize(1);
    }

    @Test
    @Tag("PAID-2")
    void aPayoutThatWasSentIsNotSentAgainOnTheNextRun() {
        theCustomersJobIsCompletedAndTheProviderHasAVerifiedAccount();
        world.clockMovesTo(PaymentWorld.PROTECTION_WINDOW_END);
        world.release.release();

        world.clock.advance(Duration.ofMinutes(1));

        assertThat(world.release.release()).isZero();
        assertThat(world.transfers.attempted()).hasSize(1);
    }

    @Test
    @Tag("PAID-2")
    void aReportThatIsStillOpenHoldsThePayoutBackUntilItIsResolved() {
        theCustomersJobIsCompletedAndTheProviderHasAVerifiedAccount();
        var held = world.payout();
        held.reportOpened();
        world.payouts.save(held);
        world.clockMovesTo(PaymentWorld.PROTECTION_WINDOW_END.plus(Duration.ofHours(5)));

        assertThat(world.release.release()).isZero();
        assertThat(world.transfers.attempted()).isEmpty();

        var resolved = world.payout();
        resolved.reportResolved();
        world.payouts.save(resolved);

        assertThat(world.release.release()).isEqualTo(1);
        assertThat(world.transfers.sent()).hasSize(1);
    }

    @Test
    @Tag("SETUP-7")
    void thePayoutWaitsWhileTheProvidersPayoutAccountIsNotVerified() {
        world.theCustomerPays();
        world.theProvidersPayoutAccountIs("acct_cimb", false);
        world.theProviderCompletesTheCustomersJob();
        world.clockMovesTo(PaymentWorld.PROTECTION_WINDOW_END);

        assertThat(world.release.release()).isZero();
        assertThat(world.transfers.attempted()).isEmpty();
        assertThat(world.payout().status()).isEqualTo(PayoutStatus.WAITING);

        world.clock.advance(Duration.ofMinutes(1));
        world.theProvidersPayoutAccountIs("acct_cimb", true);

        assertThat(world.release.release()).isEqualTo(1);
        assertThat(world.transfers.sent()).containsExactly(new Transfer(PaymentWorld.CHECKOUT, "acct_cimb", Money.ofSen(18_590)));
    }

    @Test
    @Tag("SETUP-7")
    void thePayoutWaitsWhileTheProviderHasNoPayoutAccountAtAll() {
        world.theCustomerPays();
        world.theProviderCompletesTheCustomersJob();
        world.clockMovesTo(PaymentWorld.PROTECTION_WINDOW_END);

        assertThat(world.release.release()).isZero();
        assertThat(world.payout().status()).isEqualTo(PayoutStatus.WAITING);
    }

    @Test
    @Tag("PAID-4")
    void aFriday50RinggitCancellationFeePaysTheProviderRm42Point25AtSundayFourteenHundred() {
        world.theCustomerPays();
        world.theProvidersPayoutAccountIs("acct_maybank", true);
        world.reservationEnds("CANCELLED", Money.ofRinggit(170), Money.ofRinggit(50));

        world.clockMovesTo(PaymentWorld.PROTECTION_WINDOW_END.minusSeconds(1));
        assertThat(world.release.release()).isZero();
        world.clockMovesTo(PaymentWorld.PROTECTION_WINDOW_END);
        assertThat(world.release.release()).isEqualTo(1);

        assertThat(world.transfers.sent())
                .containsExactly(new Transfer(PaymentWorld.CHECKOUT, "acct_maybank", Money.ofSen(4_225)));
    }

    @Test
    @Tag("PAID-5")
    void aRm51Point25PayoutPaysRm43Point31BecauseTheFeeOf7Point94375RoundsToRm7Point94() {
        world.theCustomerPays();
        world.theProvidersPayoutAccountIs("acct_maybank", true);
        world.theProviderCompletesTheJob(Money.ofSen(5_125));
        world.clockMovesTo(PaymentWorld.PROTECTION_WINDOW_END);

        world.release.release();

        assertThat(world.transfers.sent()).extracting(Transfer::amount).containsExactly(Money.ofSen(4_331));
    }

    @Test
    @Tag("PAID-2")
    void aPayoutIsSentToTheAccountTheProviderHasWhenItIsSentNotWhenItWasMade() {
        world.theCustomerPays();
        world.theProvidersPayoutAccountIs("acct_maybank", true);
        world.theProviderCompletesTheCustomersJob();
        world.clock.advance(Duration.ofMinutes(1));
        world.theProvidersPayoutAccountIs("acct_cimb", true);
        world.clockMovesTo(PaymentWorld.PROTECTION_WINDOW_END);

        world.release.release();

        assertThat(world.transfers.sent()).extracting(Transfer::accountReference).containsExactly("acct_cimb");
    }

    @Test
    @Tag("PAID-6")
    void aTransferThatBouncesDoesNotStopTheOtherPayoutsGoing() {
        world.theCustomerPays();
        world.theProvidersPayoutAccountIs("acct_maybank", true);
        world.theProviderCompletesTheCustomersJob();
        world.payouts.save(com.homa.payment.domain.Payout.waitingFor(
                new ReservationId("reservation-2"),
                new com.homa.payment.domain.ProviderId(PaymentWorld.KEMAS_HOME),
                Money.ofRinggit(100),
                PaymentWorld.PROTECTION_WINDOW_END));
        world.transfers.bounceTheNext(1);
        world.clockMovesTo(PaymentWorld.PROTECTION_WINDOW_END);

        assertThat(world.release.release()).isEqualTo(1);

        assertThat(world.transfers.attempted()).hasSize(2);
        assertThat(world.transfers.sent()).hasSize(1);
    }
}
