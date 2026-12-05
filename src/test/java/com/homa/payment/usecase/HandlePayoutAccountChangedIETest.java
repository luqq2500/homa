package com.homa.payment.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.ie.events.PayoutAccountChangedIE;
import com.homa.payment.domain.PayoutAccount;
import com.homa.payment.domain.ProviderId;
import java.time.Duration;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class HandlePayoutAccountChangedIETest {

    private static final ProviderId KEMAS_HOME = new ProviderId(PaymentWorld.KEMAS_HOME);

    private final PaymentWorld world = new PaymentWorld();

    private PayoutAccount kemasHomesAccount() {
        return world.accounts.find(KEMAS_HOME).orElseThrow();
    }

    @Test
    @Tag("SETUP-7")
    void theProvidersVerifiedBankAccountIsWhatTheProviderIsPaidTo() {
        world.theProvidersPayoutAccountIs("acct_maybank", true);

        assertThat(kemasHomesAccount().reference()).isEqualTo("acct_maybank");
        assertThat(kemasHomesAccount().verified()).isTrue();
        assertThat(kemasHomesAccount().asOf()).isEqualTo(world.clock.instant());
    }

    @Test
    @Tag("SETUP-7")
    void aChangedAccountReplacesTheOldOneAndIsNotVerifiedUntilItIsChecked() {
        world.theProvidersPayoutAccountIs("acct_maybank", true);
        world.clock.advance(Duration.ofMinutes(1));

        world.theProvidersPayoutAccountIs("acct_cimb", false);

        assertThat(kemasHomesAccount().reference()).isEqualTo("acct_cimb");
        assertThat(kemasHomesAccount().verified()).isFalse();
    }

    @Test
    @Tag("SETUP-7")
    void aLateDeliveryOfAnOlderAnnouncementDoesNotBringTheOldAccountBack() {
        world.clock.advance(Duration.ofMinutes(5));
        world.theProvidersPayoutAccountIs("acct_cimb", true);
        PayoutAccountChangedIE older = new PayoutAccountChangedIE(
                "older", world.clock.instant().minus(Duration.ofMinutes(5)), PaymentWorld.KEMAS_HOME, "acct_maybank", true);

        world.payoutAccountChanged.handle(older);

        assertThat(kemasHomesAccount().reference()).isEqualTo("acct_cimb");
    }

    @Test
    @Tag("SETUP-7")
    void anAnnouncementAtTheSameTimeAsTheOneInUseIsTheLatestNews() {
        world.theProvidersPayoutAccountIs("acct_maybank", false);

        world.theProvidersPayoutAccountIs("acct_maybank", true);

        assertThat(kemasHomesAccount().verified()).isTrue();
    }
}
