package com.homa.provider.usecase;

import static com.homa.provider.usecase.ProviderWorld.AZMAN;
import static com.homa.provider.usecase.ProviderWorld.GOOGLE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.ie.events.PayoutAccountChangedIE;
import com.homa.ie.events.ProviderTermsChangedIE;
import com.homa.provider.domain.AccountReference;
import com.homa.provider.domain.IdentityNumber;
import com.homa.provider.domain.PayoutAccount;
import com.homa.provider.domain.PersonId;
import com.homa.provider.domain.Provider;
import com.homa.provider.domain.ProviderId;
import com.homa.provider.domain.SignInProvider;
import com.homa.provider.domain.SignInSubject;
import com.homa.provider.domain.exception.ProviderRuleViolation;
import com.homa.provider.usecase.dto.ChangePayoutAccountRequest;
import com.homa.provider.usecase.dto.ChangePayoutAccountResponse;
import com.homa.provider.usecase.exception.PersonNotFound;
import com.homa.provider.usecase.exception.ProviderNotFound;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ChangePayoutAccountTest {

    private final ProviderWorld world = new ProviderWorld();

    private Provider provider(ProviderId id) {
        return world.providers.findById(id).orElseThrow();
    }

    @Test
    @Tag("SETUP-2")
    void theProviderGoesLiveOnceTheProvidersBankAccountIsVerifiedAndTheHelperIsAdded() {
        ProviderId id = new ProviderId(world.azmanOpensKemasHome().providerId());
        world.azmanAddsSiti();
        assertThat(provider(id).reservable()).isFalse();

        ChangePayoutAccountResponse response =
                world.payoutAccountChanger.change(new ChangePayoutAccountRequest(GOOGLE, AZMAN, "maybank"));

        assertThat(response.accountReference()).isEqualTo("acct_maybank");
        assertThat(response.reservable()).isTrue();
        assertThat(provider(id).payoutAccount())
                .contains(new PayoutAccount(new AccountReference("acct_maybank"), true));
    }

    @Test
    @Tag("SETUP-2")
    void aVerifiedAccountWithNoActiveHelperDoesNotMakeTheProviderReservable() {
        world.azmanOpensKemasHome();

        ChangePayoutAccountResponse response =
                world.payoutAccountChanger.change(new ChangePayoutAccountRequest(GOOGLE, AZMAN, "maybank"));

        assertThat(response.reservable()).isFalse();
    }

    @Test
    @Tag("SETUP-6")
    @Tag("SETUP-2")
    void theBankChecksTheAccountAgainstTheProvidersNameAndNumber() {
        world.azmanOpensKemasHome();

        world.payoutAccountChanger.change(new ChangePayoutAccountRequest(GOOGLE, AZMAN, "maybank"));

        assertThat(world.payoutVerifier.lastToken()).isEqualTo("maybank");
        assertThat(world.payoutVerifier.lastPersonName()).isEqualTo("Azman");
        assertThat(world.payoutVerifier.lastPersonNumber()).isEqualTo(new IdentityNumber("800101141234"));
    }

    @Test
    @Tag("SETUP-2")
    @Tag("SETUP-6")
    void payoutAccountHolderMustMatchTheProvider() {
        ProviderId id = world.kemasHomeGoesLive();
        int eventsBefore = world.events.all().size();
        int notificationsBefore = world.notifier.payoutChanges().size();
        world.payoutVerifier.accountIsInSomeoneElsesName();

        assertThatThrownBy(() -> world.payoutAccountChanger.change(
                        new ChangePayoutAccountRequest(GOOGLE, AZMAN, "cimb")))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("The payout account must be in the provider's own name");

        assertThat(provider(id).payoutAccount())
                .contains(new PayoutAccount(new AccountReference("acct_maybank"), true));
        assertThat(provider(id).reservable()).isTrue();
        assertThat(world.events.all()).hasSize(eventsBefore);
        assertThat(world.notifier.payoutChanges()).hasSize(notificationsBefore);
    }

    @Test
    @Tag("SETUP-7")
    void theProviderChangesBanksAndTheNewAccountReplacesTheOld() {
        ProviderId id = world.kemasHomeGoesLive();

        world.payoutAccountChanger.change(new ChangePayoutAccountRequest(GOOGLE, AZMAN, "cimb"));

        assertThat(provider(id).payoutAccount())
                .contains(new PayoutAccount(new AccountReference("acct_cimb"), true));
    }

    @Test
    @Tag("SETUP-7")
    void paymentIsToldOfEveryChangeAndOfTheNewTerms() {
        ProviderId id = world.kemasHomeGoesLive();
        int termsBefore = world.events.of(ProviderTermsChangedIE.class).size();

        world.payoutAccountChanger.change(new ChangePayoutAccountRequest(GOOGLE, AZMAN, "cimb"));

        assertThat(world.events.of(ProviderTermsChangedIE.class)).hasSize(termsBefore + 1);
        PayoutAccountChangedIE changed = world.events.last(PayoutAccountChangedIE.class);
        assertThat(changed.providerId()).isEqualTo(id.value());
        assertThat(changed.accountReference()).isEqualTo("acct_cimb");
        assertThat(changed.verified()).isTrue();
        assertThat(changed.eventId()).isNotBlank();
        assertThat(changed.occurredAt()).isEqualTo(world.clock.instant());
        assertThat(world.events.last(ProviderTermsChangedIE.class).reservable()).isTrue();
    }

    @Test
    @Tag("SETUP-7")
    void providerIsToldOfEveryPayoutAccountChange() {
        ProviderId id = world.kemasHomeGoesLive();
        PersonId azman = provider(id).personId();
        assertThat(world.notifier.payoutChanges()).containsExactly(azman);

        world.payoutAccountChanger.change(new ChangePayoutAccountRequest(GOOGLE, AZMAN, "cimb"));

        assertThat(world.notifier.payoutChanges()).containsExactly(azman, azman);
    }

    @Test
    @Tag("SETUP-7")
    void withoutAnOfferingOnlyThePayoutChangeIsAnnounced() {
        world.azmanOpensKemasHome();

        world.payoutAccountChanger.change(new ChangePayoutAccountRequest(GOOGLE, AZMAN, "maybank"));

        assertThat(world.events.of(PayoutAccountChangedIE.class)).hasSize(1);
        assertThat(world.events.of(ProviderTermsChangedIE.class)).isEmpty();
    }

    @Test
    @Tag("SETUP-7")
    void anProviderWhoseRecordIsMissingCannotChangeThePayoutAccount() {
        world.azmanOpensKemasHome();
        ProviderWorld without = new ProviderWorld();
        without.providers.save(world.providers
                .findBySignInSubject(new SignInSubject(
                        SignInProvider.GOOGLE, AZMAN))
                .orElseThrow());

        assertThatThrownBy(() -> without.payoutAccountChanger.change(
                        new ChangePayoutAccountRequest(GOOGLE, AZMAN, "maybank")))
                .isInstanceOf(PersonNotFound.class)
                .hasMessage("The provider is not known");
    }

    @Test
    @Tag("SETUP-7")
    @Tag("SETUP-3")
    void onlyAnProviderWithAProviderCanChangeAPayoutAccount() {
        assertThatThrownBy(() -> world.payoutAccountChanger.change(
                        new ChangePayoutAccountRequest(GOOGLE, "google-stranger", "maybank")))
                .isInstanceOf(ProviderNotFound.class);
    }
}
