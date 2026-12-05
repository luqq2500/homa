package com.homa.provider.usecase;

import static com.homa.provider.usecase.ProviderWorld.AZMAN;
import static com.homa.provider.usecase.ProviderWorld.GOOGLE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.ie.events.ProviderTermsChangedIE;
import com.homa.provider.domain.CheckBuilder;
import com.homa.provider.domain.Helper;
import com.homa.provider.domain.HelperStatus;
import com.homa.provider.domain.PersonId;
import com.homa.provider.domain.Provider;
import com.homa.provider.domain.ProviderId;
import com.homa.provider.domain.exception.ProviderRuleViolation;
import com.homa.provider.usecase.dto.AddHelperRequest;
import com.homa.provider.usecase.dto.AddHelperResponse;
import com.homa.provider.usecase.dto.DeactivateHelperRequest;
import com.homa.provider.usecase.dto.JoinAsHelperRequest;
import com.homa.provider.usecase.dto.ReactivateHelperRequest;
import com.homa.provider.usecase.dto.RemoveHelperRequest;
import com.homa.provider.usecase.exception.ProviderNotFound;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class TeamTest {

    private final ProviderWorld world = new ProviderWorld();

    private Provider kemasHome(ProviderId id) {
        return world.providers.findById(id).orElseThrow();
    }

    @Test
    @Tag("TEAM-1")
    void theProviderAddsTheHelperWhoIsVerifiedOnHisPhone() {
        ProviderId id = new ProviderId(world.azmanOpensKemasHome().providerId());
        world.verification.finished("v-siti", CheckBuilder.siti().build());

        AddHelperResponse added = world.helperAdder.add(new AddHelperRequest(GOOGLE, AZMAN, "v-siti"));

        assertThat(added.name()).isEqualTo("Siti");
        assertThat(kemasHome(id).helpers())
                .containsExactly(new Helper(new PersonId(added.personId()), HelperStatus.ACTIVE));
        assertThat(world.persons.findById(new PersonId(added.personId())).orElseThrow().privacyNoticeAgreedAt())
                .isEqualTo(CheckBuilder.NOW);
    }

    @Test
    @Tag("TEAM-1")
    void aHelperWhoDidNotAgreeToThePrivacyNoticeIsNotAddedAndNothingIsKept() {
        ProviderId id = new ProviderId(world.azmanOpensKemasHome().providerId());
        int peopleBefore = world.persons.count();
        world.verification.finished("v-siti", CheckBuilder.siti().withoutAgreeingToThePrivacyNotice().build());

        assertThatThrownBy(() -> world.helperAdder.add(new AddHelperRequest(GOOGLE, AZMAN, "v-siti")))
                .isInstanceOf(ProviderRuleViolation.class);

        assertThat(kemasHome(id).helpers()).isEmpty();
        assertThat(world.persons.count()).isEqualTo(peopleBefore);
    }

    @Test
    @Tag("TEAM-1")
    @Tag("SETUP-3")
    void onlyTheProviderOfAProviderCanAddHelpers() {
        world.azmanOpensKemasHome();
        world.verification.finished("v-siti", CheckBuilder.siti().build());

        assertThatThrownBy(() -> world.helperAdder.add(new AddHelperRequest(GOOGLE, "google-stranger", "v-siti")))
                .isInstanceOf(ProviderNotFound.class)
                .hasMessage("This account has no provider");
    }

    @Test
    @Tag("TEAM-1")
    void thePersonOnTheTeamAlreadyCannotBeAddedAgain() {
        world.azmanOpensKemasHome();
        world.azmanAddsSiti();
        world.verification.finished("v-siti-again", CheckBuilder.siti().build());

        assertThatThrownBy(() -> world.helperAdder.add(new AddHelperRequest(GOOGLE, AZMAN, "v-siti-again")))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("The person is already on the team");
    }

    @Test
    @Tag("TEAM-2")
    void theProviderSometimesJoinsJobsAsAHelperWhenAHelperIsOnLeave() {
        ProviderId id = new ProviderId(world.azmanOpensKemasHome().providerId());
        PersonId azmanId = kemasHome(id).personId();

        world.helperJoiner.join(new JoinAsHelperRequest(GOOGLE, AZMAN));

        assertThat(kemasHome(id).helpers()).containsExactly(new Helper(azmanId, HelperStatus.ACTIVE));
    }

    @Test
    @Tag("TEAM-3")
    void theHelperIsDeactivatedForLeaveAndReactivatedWhenSheIsBack() {
        ProviderId id = new ProviderId(world.azmanOpensKemasHome().providerId());
        String nurul = world.azmanAddsNurul();

        world.helperDeactivator.deactivate(new DeactivateHelperRequest(GOOGLE, AZMAN, nurul));
        assertThat(kemasHome(id).helpers()).containsExactly(new Helper(new PersonId(nurul), HelperStatus.INACTIVE));

        world.helperReactivator.reactivate(new ReactivateHelperRequest(GOOGLE, AZMAN, nurul));
        assertThat(kemasHome(id).helpers()).containsExactly(new Helper(new PersonId(nurul), HelperStatus.ACTIVE));
    }

    @Test
    @Tag("TEAM-4")
    void theHelperResignsAndTheProviderRemovesHerTheSameDay() {
        ProviderId id = new ProviderId(world.azmanOpensKemasHome().providerId());
        String nurul = world.azmanAddsNurul();

        world.helperRemover.remove(new RemoveHelperRequest(GOOGLE, AZMAN, nurul));

        assertThat(kemasHome(id).helpers()).containsExactly(new Helper(new PersonId(nurul), HelperStatus.REMOVED));
    }

    @Test
    @Tag("TEAM-4")
    void aRemovedHelperComesBackOnlyByBeingAddedAndVerifiedAgainAsTheSamePerson() {
        ProviderId id = new ProviderId(world.azmanOpensKemasHome().providerId());
        String nurul = world.azmanAddsNurul();
        world.helperRemover.remove(new RemoveHelperRequest(GOOGLE, AZMAN, nurul));

        assertThatThrownBy(() -> world.helperReactivator.reactivate(new ReactivateHelperRequest(GOOGLE, AZMAN, nurul)))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("A removed helper can only come back by being added and verified again");

        world.verification.finished("v-nurul-again", CheckBuilder.nurul().build());
        AddHelperResponse back = world.helperAdder.add(new AddHelperRequest(GOOGLE, AZMAN, "v-nurul-again"));

        assertThat(back.personId()).isEqualTo(nurul);
        assertThat(kemasHome(id).helpers()).containsExactly(new Helper(new PersonId(nurul), HelperStatus.ACTIVE));
        assertThat(world.persons.count()).isEqualTo(2);
    }

    @Test
    @Tag("TEAM-3")
    void aChangeToTheTeamTellsReservationTheNewTermsOnceTheOfferingIsSet() {
        ProviderId id = world.kemasHomeGoesLive();
        int before = world.events.of(ProviderTermsChangedIE.class).size();
        String siti = kemasHome(id).helpers().get(0).personId().value();

        world.helperDeactivator.deactivate(new DeactivateHelperRequest(GOOGLE, AZMAN, siti));

        assertThat(world.events.of(ProviderTermsChangedIE.class)).hasSize(before + 1);
        ProviderTermsChangedIE terms = world.events.last(ProviderTermsChangedIE.class);
        assertThat(terms.providerId()).isEqualTo(id.value());
        assertThat(terms.activeHelperCount()).isZero();
        assertThat(terms.reservable()).isFalse();
    }

    @Test
    @Tag("TEAM-1")
    @Tag("RES-18")
    void teamChangesRepublishTheActiveHelperCount() {
        ProviderId id = world.kemasHomeGoesLive();
        String nurul = world.azmanAddsNurul();
        assertThat(world.events.last(ProviderTermsChangedIE.class).activeHelperCount()).isEqualTo(2);

        world.helperDeactivator.deactivate(new DeactivateHelperRequest(GOOGLE, AZMAN, nurul));
        assertThat(world.events.last(ProviderTermsChangedIE.class).activeHelperCount()).isEqualTo(1);

        world.helperReactivator.reactivate(new ReactivateHelperRequest(GOOGLE, AZMAN, nurul));
        assertThat(world.events.last(ProviderTermsChangedIE.class).activeHelperCount()).isEqualTo(2);

        world.helperRemover.remove(new RemoveHelperRequest(GOOGLE, AZMAN, nurul));
        assertThat(world.events.last(ProviderTermsChangedIE.class).activeHelperCount()).isEqualTo(1);

        world.helperJoiner.join(new JoinAsHelperRequest(GOOGLE, AZMAN));
        assertThat(world.events.last(ProviderTermsChangedIE.class).activeHelperCount()).isEqualTo(2);
        assertThat(world.events.last(ProviderTermsChangedIE.class).providerId()).isEqualTo(id.value());
    }

    @Test
    @Tag("TEAM-1")
    void withoutAnOfferingThereAreNoTermsToAnnounce() {
        world.azmanOpensKemasHome();

        world.azmanAddsSiti();

        assertThat(world.events.all()).isEmpty();
    }
}
