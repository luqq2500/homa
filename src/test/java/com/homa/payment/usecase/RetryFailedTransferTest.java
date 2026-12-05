package com.homa.payment.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.kernel.Money;
import com.homa.payment.domain.PayoutStatus;
import com.homa.payment.usecase.ScriptedTransfers.Transfer;
import java.time.Duration;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Kemas Home's RM220 job is owed on Sunday at 14:00, and the transfer to its account bounces. */
class RetryFailedTransferTest {

    private final PaymentWorld world = new PaymentWorld();

    private void aTransferToTheProviderBouncesOnSundayAtFourteenHundred(int times) {
        world.theCustomerPays();
        world.theProvidersPayoutAccountIs("acct_maybank", true);
        world.theProviderCompletesTheCustomersJob();
        world.transfers.bounceTheNext(times);
        world.clockMovesTo(PaymentWorld.PROTECTION_WINDOW_END);
        world.release.release();
    }

    @Test
    @Tag("PAID-6")
    void aTransferThatBouncesIsTriedOnceMoreAndGoesThrough() {
        aTransferToTheProviderBouncesOnSundayAtFourteenHundred(1);
        assertThat(world.payout().status()).isEqualTo(PayoutStatus.RETRYING);

        world.clock.advance(Duration.ofMinutes(15));
        assertThat(world.retry.retry()).isEqualTo(1);

        assertThat(world.payout().status()).isEqualTo(PayoutStatus.RELEASED);
        assertThat(world.transfers.attempted()).hasSize(2);
        assertThat(world.transfers.sent())
                .containsExactly(new Transfer(PaymentWorld.CHECKOUT, "acct_maybank", Money.ofSen(18_590)));
    }

    @Test
    @Tag("PAID-6")
    void theReleaseRunDoesNotTryAFailedTransferAgain() {
        aTransferToTheProviderBouncesOnSundayAtFourteenHundred(1);

        world.clock.advance(Duration.ofMinutes(15));

        assertThat(world.release.release()).isZero();
        assertThat(world.transfers.attempted()).hasSize(1);
    }

    @Test
    @Tag("PAID-6")
    void aPayoutToTheProviderThatBouncesAndFailsOnTheRetryGoesToSupport() {
        aTransferToTheProviderBouncesOnSundayAtFourteenHundred(2);

        world.clock.advance(Duration.ofMinutes(15));
        assertThat(world.retry.retry()).isZero();

        assertThat(world.payout().status()).isEqualTo(PayoutStatus.NEEDS_SUPPORT);
        assertThat(world.transfers.attempted()).hasSize(2);
        assertThat(world.transfers.sent()).isEmpty();
    }

    @Test
    @Tag("PAID-6")
    void aPayoutWithSupportIsNotTriedAgain() {
        aTransferToTheProviderBouncesOnSundayAtFourteenHundred(2);
        world.clock.advance(Duration.ofMinutes(15));
        world.retry.retry();

        world.clock.advance(Duration.ofDays(1));

        assertThat(world.retry.retry()).isZero();
        assertThat(world.release.release()).isZero();
        assertThat(world.transfers.attempted()).hasSize(2);
        assertThat(world.payout().status()).isEqualTo(PayoutStatus.NEEDS_SUPPORT);
    }

    @Test
    @Tag("PAID-6")
    void nothingIsTriedAgainWhenNoTransferFailed() {
        world.theCustomerPays();
        world.theProviderCompletesTheCustomersJob();
        world.theProvidersPayoutAccountIs("acct_maybank", true);
        world.clockMovesTo(PaymentWorld.PROTECTION_WINDOW_END);

        assertThat(world.retry.retry()).isZero();
        assertThat(world.transfers.attempted()).isEmpty();
    }

    @Test
    @Tag("SETUP-7")
    void aRetryWaitsWhileTheProvidersAccountIsNotVerified() {
        aTransferToTheProviderBouncesOnSundayAtFourteenHundred(1);
        world.clock.advance(Duration.ofMinutes(1));
        world.theProvidersPayoutAccountIs("acct_cimb", false);

        assertThat(world.retry.retry()).isZero();
        assertThat(world.payout().status()).isEqualTo(PayoutStatus.RETRYING);

        world.clock.advance(Duration.ofMinutes(1));
        world.theProvidersPayoutAccountIs("acct_cimb", true);

        assertThat(world.retry.retry()).isEqualTo(1);
        assertThat(world.transfers.sent()).extracting(Transfer::accountReference).containsExactly("acct_cimb");
    }
}
