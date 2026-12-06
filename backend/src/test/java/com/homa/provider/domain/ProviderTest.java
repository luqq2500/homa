package com.homa.provider.domain;

import static com.homa.provider.domain.ProviderFixtures.kemasHome;
import static com.homa.provider.domain.ProviderFixtures.kemasHomeWithVerifiedPayout;
import static com.homa.provider.domain.ProviderFixtures.sitiAndNurul;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.provider.domain.exception.RuleViolation;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ProviderTest {

    @Test
    @Tag("PRV-1")
    void aProviderOpensWithItsVerifiedOwner() {
        Provider provider = kemasHome();

        assertThat(provider.owner().name()).isEqualTo("Azman");
        assertThat(provider.subject()).isEqualTo("google|azman");
        assertThat(provider.hasVerifiedPayoutAccount()).isFalse();
        assertThat(provider.suspended()).isFalse();
        assertThat(provider.closed()).isFalse();
    }

    @Test
    @Tag("PRV-8")
    void reservableWithVerifiedPayoutAccountInOwnersNameAndOneActiveHelper() {
        // Kemas Home goes live once Azman's bank account is verified and Siti is added.
        Provider provider = kemasHomeWithVerifiedPayout();

        assertThat(provider.isReservable(Team.empty().add(ProviderFixtures.siti()))).isTrue();
        assertThat(provider.isReservable(sitiAndNurul())).isTrue();
    }

    @Test
    @Tag("PRV-8")
    void notReservableWithoutActiveHelper() {
        Provider provider = kemasHomeWithVerifiedPayout();

        assertThat(provider.isReservable(Team.empty())).isFalse();
        assertThat(provider.isReservable(sitiAndNurul().deactivate("p-siti", 1).deactivate("p-nurul", 0))).isFalse();
    }

    @Test
    @Tag("PRV-8")
    void notReservableWithoutAVerifiedPayoutAccount() {
        assertThat(kemasHome().isReservable(sitiAndNurul())).isFalse();
        assertThat(kemasHome().changePayoutAccount("bank-1").isReservable(sitiAndNurul())).isFalse();
    }

    @Test
    @Tag("PRV-5")
    @Tag("PRV-8")
    void payoutAccountMustBeInOwnersName() {
        Provider provider = kemasHome().changePayoutAccount("bank-1").payoutAccountChecked("bank-1", false);

        assertThat(provider.hasVerifiedPayoutAccount()).isFalse();
        assertThat(provider.isReservable(sitiAndNurul())).isFalse();
    }

    @Test
    @Tag("PRV-9")
    void changedPayoutAccountStaysPendingUntilVerified() {
        // Kemas Home changes banks on Thursday; the new account is pending until it is verified.
        Provider changed = kemasHomeWithVerifiedPayout().changePayoutAccount("bank-2");

        assertThat(changed.payoutAccount()).isEqualTo(new PayoutAccount("bank-2", false));
        assertThat(changed.hasVerifiedPayoutAccount()).isFalse();

        Provider verified = changed.payoutAccountChecked("bank-2", true);
        assertThat(verified.payoutAccount()).isEqualTo(new PayoutAccount("bank-2", true));
        assertThat(verified.hasVerifiedPayoutAccount()).isTrue();
    }

    @Test
    @Tag("PRV-9")
    void theCheckOfAnOlderAccountChangesNothing() {
        Provider changed = kemasHomeWithVerifiedPayout().changePayoutAccount("bank-2");

        assertThat(changed.payoutAccountChecked("bank-1", true)).isEqualTo(changed);
        assertThat(kemasHome().payoutAccountChecked("bank-1", true)).isEqualTo(kemasHome());
    }

    @Test
    @Tag("PRV-10")
    void cannotCloseWhileItHasRequestedOrReservedReservations() {
        // Kemas Home must cancel Aisyah's Saturday reservation before it can close.
        assertThatThrownBy(() -> kemasHome().close(1))
                .isInstanceOfSatisfying(RuleViolation.class, e -> assertThat(e.rule()).isEqualTo("PRV-10"));
    }

    @Test
    @Tag("PRV-10")
    void closesWhenNothingIsOpen() {
        Provider closed = kemasHomeWithVerifiedPayout().close(0);

        assertThat(closed.closed()).isTrue();
        assertThat(closed.isReservable(sitiAndNurul())).isFalse();
    }

    @Test
    @Tag("RPT-12")
    void notReservableWhileSuspended() {
        Provider suspended = kemasHomeWithVerifiedPayout().suspend();

        assertThat(suspended.suspended()).isTrue();
        assertThat(suspended.isReservable(sitiAndNurul())).isFalse();
    }

    @Test
    @Tag("RPT-12")
    void reservableAgainAtOnceWhenSuspensionIsLifted() {
        Provider lifted = kemasHomeWithVerifiedPayout().suspend().liftSuspension();

        assertThat(lifted.suspended()).isFalse();
        assertThat(lifted.isReservable(sitiAndNurul())).isTrue();
    }

    @Test
    @Tag("RPT-12")
    void aLiftedSuspensionDoesNotMakeAnUnverifiedProviderReservable() {
        assertThat(kemasHome().suspend().liftSuspension().isReservable(sitiAndNurul())).isFalse();
    }

    @Test
    @Tag("PRV-9")
    void everyChangeKeepsTheRestOfTheProvider() {
        Provider provider = kemasHomeWithVerifiedPayout();

        for (Provider changed : new Provider[] {
            provider.suspend(), provider.liftSuspension(), provider.close(0), provider.changePayoutAccount("x"),
            provider.payoutAccountChecked("bank-1", true)
        }) {
            assertThat(changed.id()).isEqualTo("kemas-home");
            assertThat(changed.subject()).isEqualTo("google|azman");
            assertThat(changed.owner()).isEqualTo(provider.owner());
        }
        assertThat(provider.suspend().payoutAccount()).isEqualTo(provider.payoutAccount());
        assertThat(provider.close(0).suspended()).isFalse();
        assertThat(provider.suspend().close(0).suspended()).isTrue();
        assertThat(provider.close(0).liftSuspension().closed()).isTrue();
        assertThat(provider.changePayoutAccount("x").closed()).isFalse();
        assertThat(provider.suspend().changePayoutAccount("x").suspended()).isTrue();
        assertThat(provider.suspend().payoutAccountChecked("bank-1", true).suspended()).isTrue();
    }

    @Test
    @Tag("PRV-3")
    void theOwnersPersonCanBeUpdated() {
        Provider provider = kemasHomeWithVerifiedPayout().suspend();

        Provider updated = provider.withOwner(provider.owner().withPendingPhoto("new-face"));

        assertThat(updated.owner().pendingPhotoId()).isEqualTo("new-face");
        assertThat(updated.payoutAccount()).isEqualTo(provider.payoutAccount());
        assertThat(updated.suspended()).isTrue();
        assertThat(updated.closed()).isFalse();
    }
}
