package com.homa.provider.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.ie.events.ProviderTermsChangedIE;
import com.homa.provider.domain.Provider;
import com.homa.provider.domain.Residency;
import com.homa.provider.domain.Team;
import com.homa.provider.domain.exception.RuleViolation;
import com.homa.provider.usecase.dto.HelperAdditionRequest;
import com.homa.provider.usecase.dto.HelperDeactivationRequest;
import com.homa.provider.usecase.dto.HelperReactivationRequest;
import com.homa.provider.usecase.dto.HelperRemovalRequest;
import com.homa.provider.usecase.dto.OwnerAsHelperRequest;
import com.homa.provider.usecase.exception.IdentityCheckFailed;
import com.homa.provider.usecase.exception.ProviderNotFound;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class TeamUseCasesTest {

    private final ProviderWorld world = new ProviderWorld();

    private AddHelper helperAdder() {
        return new AddHelper(world.providerRepository, world.teamRepository, world.identityService, world.terms, world.clock);
    }

    private DeactivateHelper deactivator() {
        return new DeactivateHelper(world.providerRepository, world.teamRepository, world.offeringRepository, world.terms);
    }

    private RemoveHelper remover() {
        return new RemoveHelper(world.providerRepository, world.teamRepository, world.offeringRepository, world.terms);
    }

    private ReactivateHelper reactivator() {
        return new ReactivateHelper(world.providerRepository, world.teamRepository, world.terms);
    }

    @Test
    @Tag("PRV-11")
    void helperIsVerifiedWithOwnPrivacyConsent() {
        // On Azman's phone, Siti scans her MyKad, takes a face photo and ticks the privacy notice.
        world.kemasHome();
        world.passedChecks.put("check-siti", ProviderWorld.sitiIdentity());

        String helperId = helperAdder().add(new HelperAdditionRequest("kemas-home", "check-siti", true)).helperId();

        Team team = world.teams.get("kemas-home");
        assertThat(team.members()).singleElement().satisfies(m -> {
            assertThat(m.person().id()).isEqualTo(helperId);
            assertThat(m.person().name()).isEqualTo("Siti");
            assertThat(m.person().privacyConsent()).isTrue();
            assertThat(m.status()).isEqualTo(Team.Status.ACTIVE);
        });
    }

    @Test
    @Tag("PRV-11")
    void aHelperWhoDoesNotAgreeOrFailsTheCheckIsNotAdded() {
        world.kemasHome();
        world.passedChecks.put("check-siti", ProviderWorld.sitiIdentity());
        world.passedChecks.put("check-teen", ProviderWorld.identity("Teen", "1", ProviderWorld.TODAY.minusYears(17), Residency.CITIZEN));

        assertThatThrownBy(() -> helperAdder().add(new HelperAdditionRequest("kemas-home", "check-siti", false))).isInstanceOf(RuleViolation.class);
        assertThatThrownBy(() -> helperAdder().add(new HelperAdditionRequest("kemas-home", "check-teen", true))).isInstanceOf(RuleViolation.class);
        assertThatThrownBy(() -> helperAdder().add(new HelperAdditionRequest("kemas-home", "check-none", true))).isInstanceOf(IdentityCheckFailed.class);

        assertThat(world.teams).isEmpty();
        assertThat(world.events).isEmpty();
    }

    @Test
    @Tag("PRV-11")
    void aProviderThatDoesNotExistGetsNoHelper() {
        world.passedChecks.put("check-siti", ProviderWorld.sitiIdentity());

        assertThatThrownBy(() -> helperAdder().add(new HelperAdditionRequest("nobody", "check-siti", true))).isInstanceOf(ProviderNotFound.class);
    }

    @Test
    @Tag("PRV-8")
    void firstActiveHelperWithVerifiedAccountPublishesProviderReservable() {
        // Kemas Home goes live once Azman's bank account is verified and Siti is added.
        Provider provider = world.kemasHome();
        world.withOffering(1);
        world.passedChecks.put("check-siti", ProviderWorld.sitiIdentity());

        helperAdder().add(new HelperAdditionRequest(provider.id(), "check-siti", true));

        ProviderTermsChangedIE terms = world.onlyPublished(ProviderTermsChangedIE.class);
        assertThat(terms.providerId()).isEqualTo("kemas-home");
        assertThat(terms.reservable()).isTrue();
        assertThat(terms.activeHelpers()).isEqualTo(1);
    }

    @Test
    @Tag("PRV-12")
    void theOwnerJoinsTheirOwnTeamAsAHelper() {
        world.kemasHome();

        var response = new AddOwnerAsHelper(world.providerRepository, world.teamRepository, world.terms)
                .add(new OwnerAsHelperRequest("kemas-home"));

        assertThat(response.activeHelpers()).isEqualTo(1);
        assertThat(world.teams.get("kemas-home").members()).singleElement().satisfies(m -> assertThat(m.person().name()).isEqualTo("Azman"));
    }

    @Test
    @Tag("PRV-12")
    void theOwnerJoiningAsAHelperPublishesTheNewActiveHelperCount() {
        world.kemasHome();
        world.withOffering(1);

        new AddOwnerAsHelper(world.providerRepository, world.teamRepository, world.terms).add(new OwnerAsHelperRequest("kemas-home"));

        ProviderTermsChangedIE terms = world.onlyPublished(ProviderTermsChangedIE.class);
        assertThat(terms.activeHelpers()).isEqualTo(1);
        assertThat(terms.reservable()).isTrue();
    }

    @Test
    @Tag("PRV-13")
    @Tag("PRV-16")
    void deactivationPublishesNewActiveHelperCount() {
        // Azman deactivates Nurul on Wednesday: from then on customers can reserve only 1 helper at a time.
        world.kemasHome();
        world.withSitiAndNurul();
        world.withOffering(1);

        var response = deactivator().deactivate(new HelperDeactivationRequest("kemas-home", "p-nurul"));

        assertThat(response.activeHelpers()).isEqualTo(1);
        assertThat(world.onlyPublished(ProviderTermsChangedIE.class).activeHelpers()).isEqualTo(1);
    }

    @Test
    @Tag("PRV-15")
    void deactivationBelowTheOfferingsMinimumHelpersIsRefusedAndNothingChanges() {
        world.kemasHome();
        world.withSitiAndNurul();
        world.withOffering(2);

        assertThatThrownBy(() -> deactivator().deactivate(new HelperDeactivationRequest("kemas-home", "p-nurul")))
                .isInstanceOfSatisfying(RuleViolation.class, e -> assertThat(e.rule()).isEqualTo("PRV-15"));

        assertThat(world.teams.get("kemas-home").activeHelpers()).isEqualTo(2);
        assertThat(world.events).isEmpty();
    }

    @Test
    @Tag("PRV-15")
    void beforeAnOfferingIsSetTheMinimumIsOneHelper() {
        world.kemasHome();
        world.withSitiAndNurul();
        deactivator().deactivate(new HelperDeactivationRequest("kemas-home", "p-nurul"));

        assertThatThrownBy(() -> deactivator().deactivate(new HelperDeactivationRequest("kemas-home", "p-siti")))
                .isInstanceOfSatisfying(RuleViolation.class, e -> assertThat(e.rule()).isEqualTo("PRV-15"));
        assertThatThrownBy(() -> remover().remove(new HelperRemovalRequest("kemas-home", "p-siti")))
                .isInstanceOfSatisfying(RuleViolation.class, e -> assertThat(e.rule()).isEqualTo("PRV-15"));
    }

    @Test
    @Tag("PRV-13")
    void aDeactivatedHelperCanBeReactivated() {
        world.kemasHome();
        world.withSitiAndNurul();
        world.withOffering(1);
        deactivator().deactivate(new HelperDeactivationRequest("kemas-home", "p-nurul"));

        var response = reactivator().reactivate(new HelperReactivationRequest("kemas-home", "p-nurul"));

        assertThat(response.activeHelpers()).isEqualTo(2);
        assertThat(world.published(ProviderTermsChangedIE.class)).extracting(ProviderTermsChangedIE::activeHelpers).containsExactly(1, 2);
    }

    @Test
    @Tag("PRV-14")
    @Tag("PRV-16")
    void removalPublishesNewActiveHelperCount() {
        // Nurul resigns and Azman removes her the same day.
        world.kemasHome();
        world.withSitiAndNurul();
        world.withOffering(1);

        var response = remover().remove(new HelperRemovalRequest("kemas-home", "p-nurul"));

        assertThat(response.activeHelpers()).isEqualTo(1);
        assertThat(world.onlyPublished(ProviderTermsChangedIE.class).activeHelpers()).isEqualTo(1);
        assertThatThrownBy(() -> reactivator().reactivate(new HelperReactivationRequest("kemas-home", "p-nurul")))
                .isInstanceOfSatisfying(RuleViolation.class, e -> assertThat(e.rule()).isEqualTo("PRV-14"));
    }
}
