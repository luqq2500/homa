package com.homa.provider.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.provider.domain.exception.ProviderRuleViolation;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ProviderTest {

    private final Person azman = CheckBuilder.azman().verifiedPerson();
    private final PersonId siti = PersonId.generate();
    private final PersonId nurul = PersonId.generate();
    private final AccountReference maybank = new AccountReference("acct_maybank");
    private final AccountReference cimb = new AccountReference("acct_cimb");

    private Provider kemasHome() {
        return Provider.open(
                ProviderId.generate(), "Kemas Home", azman, new SignInSubject(SignInProvider.GOOGLE, "google-azman"));
    }

    private Provider kemasHomeOnTheMap() {
        Provider kemasHome = kemasHome();
        kemasHome.changePayoutAccount(maybank);
        kemasHome.verifyPayoutAccount(maybank, true);
        kemasHome.addHelper(siti);
        return kemasHome;
    }

    @Test
    @Tag("SETUP-1")
    void aProviderBelongsToItsOneProvider() {
        ProviderId id = ProviderId.generate();

        Provider kemasHome = Provider.open(id, "Kemas Home", azman, new SignInSubject(SignInProvider.APPLE, "a-1"));

        assertThat(kemasHome.id()).isEqualTo(id);
        assertThat(kemasHome.name()).isEqualTo("Kemas Home");
        assertThat(kemasHome.personId()).isEqualTo(azman.id());
        assertThat(kemasHome.helpers()).isEmpty();
        assertThat(kemasHome.payoutAccount()).isEmpty();
        assertThat(kemasHome.reservable()).isFalse();
    }

    @Test
    @Tag("SETUP-9")
    void aProviderIsOpenedForOneGoogleOrAppleAccount() {
        Provider withGoogle = kemasHome();
        Provider withApple = Provider.open(
                ProviderId.generate(), "Kemas Home", azman, new SignInSubject(SignInProvider.APPLE, "apple-azman"));

        assertThat(withGoogle.signInSubject()).isEqualTo(new SignInSubject(SignInProvider.GOOGLE, "google-azman"));
        assertThat(withApple.signInSubject()).isEqualTo(new SignInSubject(SignInProvider.APPLE, "apple-azman"));
    }

    @Test
    @Tag("SETUP-9")
    void aSignInSubjectNeedsItsProviderAndItsId() {
        assertThatNullPointerException().isThrownBy(() -> new SignInSubject(null, "x")).withMessage("provider");
        assertThatThrownBy(() -> new SignInSubject(SignInProvider.GOOGLE, " "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("The sign-in subject is required");
    }

    @Test
    @Tag("SETUP-1")
    void aProviderNeedsAnIdANameAPersonAndASignIn() {
        SignInSubject subject = new SignInSubject(SignInProvider.GOOGLE, "g");

        for (String missing : new String[] {null, "", " "}) {
            assertThatThrownBy(() -> Provider.open(ProviderId.generate(), missing, azman, subject))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("The provider name is required");
        }
        assertThatNullPointerException()
                .isThrownBy(() -> Provider.open(null, "Kemas Home", azman, subject))
                .withMessage("id");
        assertThatNullPointerException()
                .isThrownBy(() -> Provider.restore(ProviderId.generate(), "Kemas Home", null, subject, List.of(), null, false, false))
                .withMessage("personId");
        assertThatNullPointerException()
                .isThrownBy(() -> Provider.open(ProviderId.generate(), "Kemas Home", azman, null))
                .withMessage("signInSubject");
    }

    @Test
    @Tag("SETUP-2")
    void providerIsReservableOnlyWithVerifiedPayoutAccountAndActiveHelper() {
        Provider kemasHome = kemasHome();
        kemasHome.addHelper(siti);
        assertThat(kemasHome.reservable()).isFalse();

        kemasHome.changePayoutAccount(maybank);
        assertThat(kemasHome.reservable()).isFalse();

        kemasHome.verifyPayoutAccount(maybank, true);
        assertThat(kemasHome.reservable()).isTrue();

        kemasHome.deactivateHelper(siti);
        assertThat(kemasHome.reservable()).isFalse();
    }

    @Test
    @Tag("SETUP-2")
    @Tag("REPORT-10")
    void suspendedProviderIsNotReservable() {
        Provider kemasHome = kemasHome();
        kemasHome.addHelper(siti);
        kemasHome.changePayoutAccount(maybank);
        kemasHome.verifyPayoutAccount(maybank, true);

        kemasHome.suspend();
        assertThat(kemasHome.suspended()).isTrue();
        assertThat(kemasHome.reservable()).isFalse();

        kemasHome.liftSuspension();
        assertThat(kemasHome.suspended()).isFalse();
        assertThat(kemasHome.reservable()).isTrue();
    }

    @Test
    @Tag("REPORT-10")
    void aProviderCanBeSuspendedOnlyOnceAndLiftedOnlyWhenSuspended() {
        Provider kemasHome = kemasHome();

        assertThatThrownBy(kemasHome::liftSuspension)
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("This provider is not suspended");
        kemasHome.suspend();
        assertThatThrownBy(kemasHome::suspend)
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("This provider is already suspended");
    }

    @Test
    @Tag("SETUP-2")
    void aProviderWithoutAnActiveHelperCannotBeReserved() {
        Provider kemasHome = kemasHome();
        kemasHome.changePayoutAccount(maybank);
        kemasHome.verifyPayoutAccount(maybank, true);

        assertThat(kemasHome.reservable()).isFalse();
    }

    @Test
    @Tag("SETUP-2")
    void aProviderWhosePayoutAccountIsNotVerifiedCannotBeReserved() {
        Provider kemasHome = kemasHome();
        kemasHome.addHelper(siti);
        assertThat(kemasHome.reservable()).isFalse();

        kemasHome.changePayoutAccount(maybank);
        assertThat(kemasHome.reservable()).isFalse();
    }

    @Test
    @Tag("SETUP-2")
    void aPayoutAccountNotInTheProvidersNameIsNotVerified() {
        Provider kemasHome = kemasHome();
        kemasHome.changePayoutAccount(maybank);

        assertThatThrownBy(() -> kemasHome.verifyPayoutAccount(maybank, false))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("The payout account must be in the provider's own name");
        assertThat(kemasHome.payoutAccount()).contains(new PayoutAccount(maybank, false));
    }

    @Test
    @Tag("SETUP-2")
    void onlyAnActiveHelperLetsAProviderBeReserved() {
        Provider kemasHome = kemasHomeOnTheMap();

        kemasHome.deactivateHelper(siti);
        assertThat(kemasHome.reservable()).isFalse();

        kemasHome.reactivateHelper(siti);
        assertThat(kemasHome.reservable()).isTrue();

        kemasHome.removeHelper(siti);
        assertThat(kemasHome.reservable()).isFalse();
    }

    @Test
    @Tag("SETUP-7")
    void changedPayoutAccountStaysPendingUntilVerified() {
        Provider kemasHome = kemasHomeOnTheMap();

        kemasHome.changePayoutAccount(cimb);

        assertThat(kemasHome.payoutAccount()).contains(new PayoutAccount(cimb, false));
        assertThat(kemasHome.reservable()).isFalse();

        kemasHome.verifyPayoutAccount(cimb, true);

        assertThat(kemasHome.payoutAccount()).contains(new PayoutAccount(cimb, true));
        assertThat(kemasHome.reservable()).isTrue();
    }

    @Test
    @Tag("SETUP-7")
    void onlyThePendingAccountCanBeVerified() {
        Provider kemasHome = kemasHome();

        assertThatThrownBy(() -> kemasHome.verifyPayoutAccount(maybank, true))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("That payout account is not waiting to be verified");

        kemasHome.changePayoutAccount(maybank);
        assertThatThrownBy(() -> kemasHome.verifyPayoutAccount(cimb, true))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("That payout account is not waiting to be verified");

        kemasHome.verifyPayoutAccount(maybank, true);
        assertThatThrownBy(() -> kemasHome.verifyPayoutAccount(maybank, true))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("That payout account is not waiting to be verified");
    }

    @Test
    @Tag("SETUP-7")
    void aPayoutAccountNeedsItsReference() {
        assertThatNullPointerException().isThrownBy(() -> new PayoutAccount(null, true)).withMessage("reference");
        assertThatThrownBy(() -> new AccountReference(" "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("The account reference is required");
    }

    @Test
    @Tag("TEAM-1")
    void anAddedHelperIsActive() {
        Provider kemasHome = kemasHome();

        kemasHome.addHelper(siti);

        assertThat(kemasHome.helpers()).containsExactly(new Helper(siti, HelperStatus.ACTIVE));
        assertThat(kemasHome.activeHelperCount()).isEqualTo(1);
    }

    @Test
    @Tag("TEAM-1")
    void aPersonCannotBeAddedTwice() {
        Provider kemasHome = kemasHome();
        kemasHome.addHelper(siti);

        assertThatThrownBy(() -> kemasHome.addHelper(siti))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("The person is already on the team");

        kemasHome.deactivateHelper(siti);
        assertThatThrownBy(() -> kemasHome.addHelper(siti))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("The person is already on the team");
    }

    @Test
    @Tag("TEAM-2")
    void providerCanJoinAsAHelper() {
        Provider kemasHome = kemasHomeOnTheMap();

        kemasHome.providerJoinsAsHelper();

        assertThat(kemasHome.helpers())
                .containsExactly(new Helper(siti, HelperStatus.ACTIVE), new Helper(azman.id(), HelperStatus.ACTIVE));
        assertThat(kemasHome.activeHelperCount()).isEqualTo(2);
    }

    @Test
    @Tag("TEAM-2")
    void theProviderAloneIsEnoughToBeReserved() {
        Provider kemasHome = kemasHome();
        kemasHome.changePayoutAccount(maybank);
        kemasHome.verifyPayoutAccount(maybank, true);

        kemasHome.providerJoinsAsHelper();

        assertThat(kemasHome.reservable()).isTrue();
    }

    @Test
    @Tag("TEAM-3")
    void deactivatedHelperDoesNotCount() {
        Provider kemasHome = kemasHomeOnTheMap();
        kemasHome.addHelper(nurul);

        kemasHome.deactivateHelper(nurul);
        assertThat(kemasHome.helpers())
                .containsExactly(new Helper(siti, HelperStatus.ACTIVE), new Helper(nurul, HelperStatus.INACTIVE));
        assertThat(kemasHome.activeHelperCount()).isEqualTo(1);

        kemasHome.reactivateHelper(nurul);
        assertThat(kemasHome.helpers())
                .containsExactly(new Helper(siti, HelperStatus.ACTIVE), new Helper(nurul, HelperStatus.ACTIVE));
        assertThat(kemasHome.activeHelperCount()).isEqualTo(2);
    }

    @Test
    @Tag("TEAM-3")
    void onlyAnActiveHelperCanBeDeactivatedAndOnlyAnInactiveOneReactivated() {
        Provider kemasHome = kemasHomeOnTheMap();
        PersonId stranger = PersonId.generate();

        assertThatThrownBy(() -> kemasHome.reactivateHelper(siti))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("Only an inactive helper can be reactivated");
        assertThatThrownBy(() -> kemasHome.deactivateHelper(stranger))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("Only an active helper can be deactivated");
        assertThatThrownBy(() -> kemasHome.reactivateHelper(stranger))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("Only an inactive helper can be reactivated");

        kemasHome.deactivateHelper(siti);
        assertThatThrownBy(() -> kemasHome.deactivateHelper(siti))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("Only an active helper can be deactivated");
    }

    @Test
    @Tag("TEAM-4")
    void theHelperResignsAndTheProviderRemovesHerTheSameDay() {
        Provider kemasHome = kemasHomeOnTheMap();
        kemasHome.addHelper(nurul);

        kemasHome.removeHelper(nurul);

        assertThat(kemasHome.helpers())
                .containsExactly(new Helper(siti, HelperStatus.ACTIVE), new Helper(nurul, HelperStatus.REMOVED));
        assertThat(kemasHome.activeHelperCount()).isEqualTo(1);
    }

    @Test
    @Tag("TEAM-4")
    void anInactiveHelperCanBeRemoved() {
        Provider kemasHome = kemasHomeOnTheMap();
        kemasHome.deactivateHelper(siti);

        kemasHome.removeHelper(siti);

        assertThat(kemasHome.helpers()).containsExactly(new Helper(siti, HelperStatus.REMOVED));
    }

    @Test
    @Tag("TEAM-4")
    void aHelperWhoIsNotOnTheTeamCannotBeRemoved() {
        Provider kemasHome = kemasHomeOnTheMap();
        kemasHome.removeHelper(siti);

        assertThatThrownBy(() -> kemasHome.removeHelper(siti))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("The person is not on the team");
        assertThatThrownBy(() -> kemasHome.removeHelper(PersonId.generate()))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("The person is not on the team");
    }

    @Test
    @Tag("TEAM-4")
    void removedHelperCannotBeReactivated() {
        Provider kemasHome = kemasHomeOnTheMap();
        kemasHome.removeHelper(siti);

        assertThatThrownBy(() -> kemasHome.reactivateHelper(siti))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("A removed helper can only come back by being added and verified again");
        assertThat(kemasHome.helpers()).containsExactly(new Helper(siti, HelperStatus.REMOVED));
    }

    @Test
    @Tag("TEAM-4")
    void aRemovedHelperComesBackByBeingAddedAgain() {
        Provider kemasHome = kemasHomeOnTheMap();
        kemasHome.removeHelper(siti);

        kemasHome.addHelper(siti);

        assertThat(kemasHome.helpers()).containsExactly(new Helper(siti, HelperStatus.ACTIVE));
    }

    @Test
    @Tag("TEAM-3")
    void aHelperNeedsAPersonAndAStatus() {
        assertThatNullPointerException().isThrownBy(() -> new Helper(null, HelperStatus.ACTIVE)).withMessage("personId");
        assertThatNullPointerException().isThrownBy(() -> new Helper(siti, null)).withMessage("status");
        assertThat(new Helper(siti, HelperStatus.ACTIVE).isActive()).isTrue();
        assertThat(new Helper(siti, HelperStatus.INACTIVE).isActive()).isFalse();
        assertThat(new Helper(siti, HelperStatus.REMOVED).isActive()).isFalse();
    }

    @Test
    @Tag("TEAM-1")
    void theProviderAndEveryoneOnTheTeamBelongToItButARemovedHelperDoesNot() {
        Provider kemasHome = kemasHomeOnTheMap();
        kemasHome.addHelper(nurul);
        kemasHome.deactivateHelper(nurul);

        assertThat(kemasHome.includes(azman.id())).isTrue();
        assertThat(kemasHome.includes(siti)).isTrue();
        assertThat(kemasHome.includes(nurul)).isTrue();
        assertThat(kemasHome.includes(PersonId.generate())).isFalse();

        kemasHome.removeHelper(nurul);
        assertThat(kemasHome.includes(nurul)).isFalse();
    }

    @Test
    void theTeamListCannotBeUsedToChangeTheTeam() {
        Provider kemasHome = kemasHomeOnTheMap();

        assertThatThrownBy(() -> kemasHome.helpers().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThat(kemasHome.helpers()).hasSize(1);
    }

    @Test
    @Tag("SETUP-8")
    void theProviderWithNoOpenReservationsClosesItsAccount() {
        Provider kemasHome = kemasHomeOnTheMap();

        kemasHome.close(0);

        assertThat(kemasHome.closed()).isTrue();
    }

    @Test
    @Tag("SETUP-8")
    void providerWithOpenReservationsCannotClose() {
        Provider kemasHome = kemasHomeOnTheMap();

        assertThatThrownBy(() -> kemasHome.close(1))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("Cancel or finish your open reservations before you close your account. Open now: 1");
        assertThatThrownBy(() -> kemasHome.close(3))
                .hasMessage("Cancel or finish your open reservations before you close your account. Open now: 3");
        assertThat(kemasHome.closed()).isFalse();
        assertThat(kemasHome.reservable()).isTrue();

        kemasHome.close(0);

        assertThat(kemasHome.closed()).isTrue();
    }

    @Test
    @Tag("SETUP-8")
    void aClosedProviderCannotBeReservedEvenWithAVerifiedAccountAndAnActiveHelper() {
        Provider kemasHome = kemasHomeOnTheMap();
        assertThat(kemasHome.reservable()).isTrue();

        kemasHome.close(0);

        assertThat(kemasHome.reservable()).isFalse();
        assertThat(kemasHome.payoutAccount()).isPresent();
        assertThat(kemasHome.activeHelperCount()).isEqualTo(1);
    }

    @Test
    @Tag("SETUP-8")
    void aProviderThatIsAlreadyClosedCannotCloseAgain() {
        Provider kemasHome = kemasHomeOnTheMap();
        kemasHome.close(0);

        assertThatThrownBy(() -> kemasHome.close(0))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("This provider is already closed");
    }

    @Test
    @Tag("SETUP-8")
    void aClosedProviderStaysClosedWhenItIsStoredAndComesBack() {
        Provider restored = Provider.restore(
                ProviderId.generate(),
                "Kemas Home",
                azman.id(),
                new SignInSubject(SignInProvider.GOOGLE, "google-azman"),
                List.of(new Helper(siti, HelperStatus.ACTIVE)),
                new PayoutAccount(maybank, true),
                true,
                false);

        assertThat(restored.closed()).isTrue();
        assertThat(restored.reservable()).isFalse();
    }

    @Test
    void aStoredProviderComesBackAsItWas() {
        ProviderId id = ProviderId.generate();
        SignInSubject subject = new SignInSubject(SignInProvider.APPLE, "apple-azman");
        List<Helper> team = List.of(new Helper(siti, HelperStatus.INACTIVE), new Helper(nurul, HelperStatus.ACTIVE));

        Provider restored = Provider.restore(id, "Kemas Home", azman.id(), subject, team, new PayoutAccount(cimb, true), false, false);

        assertThat(restored.id()).isEqualTo(id);
        assertThat(restored.name()).isEqualTo("Kemas Home");
        assertThat(restored.personId()).isEqualTo(azman.id());
        assertThat(restored.signInSubject()).isEqualTo(subject);
        assertThat(restored.helpers()).isEqualTo(team);
        assertThat(restored.payoutAccount()).contains(new PayoutAccount(cimb, true));
        assertThat(restored.reservable()).isTrue();
    }
}
