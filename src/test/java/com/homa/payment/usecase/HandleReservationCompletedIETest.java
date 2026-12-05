package com.homa.payment.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.kernel.Money;
import com.homa.payment.domain.Payout;
import com.homa.payment.domain.PayoutStatus;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class HandleReservationCompletedIETest {

    private final PaymentWorld world = new PaymentWorld();

    @Test
    @Tag("PAID-2")
    void whenTheProviderCompletesTheJobItsPayoutWaitsForTheProtectionWindowToEnd() {
        world.theCustomerPays();

        world.theProviderCompletesTheCustomersJob();

        Payout payout = world.payout();
        assertThat(payout.status()).isEqualTo(PayoutStatus.WAITING);
        assertThat(payout.earning()).isEqualTo(Money.ofRinggit(220));
        assertThat(payout.providerId().value()).isEqualTo(PaymentWorld.KEMAS_HOME);
        assertThat(payout.protectionWindowEnd()).isEqualTo(PaymentWorld.PROTECTION_WINDOW_END);
        assertThat(payout.openReports()).isZero();
    }

    @Test
    @Tag("HANDLE-4")
    void aJobNotMarkedCompletedHasNoPayoutSoThePayoutWaitsForTheJob() {
        world.theCustomerPays();
        world.theProvidersPayoutAccountIs("acct_maybank", true);
        world.clockMovesTo(PaymentWorld.PROTECTION_WINDOW_END.plusSeconds(3_600));

        assertThat(world.release.release()).isZero();

        assertThat(world.payouts.count()).isZero();
        assertThat(world.transfers.attempted()).isEmpty();
    }

    @Test
    @Tag("PAID-3")
    void thePayoutKeepsTheFeeInForceWhenItWasMade() {
        world.theCustomerPays();

        world.theProviderCompletesTheCustomersJob();

        assertThat(world.payout().platformFee()).isEqualTo(Payout.PLATFORM_FEE);
    }

    @Test
    @Tag("PAID-2")
    void theSameCompletionToldAgainKeepsOnePayoutAsItWas() {
        world.theCustomerPays();
        world.theProviderCompletesTheCustomersJob();
        world.theProvidersPayoutAccountIs("acct_maybank", true);
        world.clockMovesTo(PaymentWorld.PROTECTION_WINDOW_END);
        world.release.release();

        world.theProviderCompletesTheCustomersJob();

        assertThat(world.payouts.count()).isEqualTo(1);
        assertThat(world.payout().status()).isEqualTo(PayoutStatus.RELEASED);
    }
}
