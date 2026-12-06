package com.homa.provider.domain;

import static com.homa.provider.domain.ProviderFixtures.azman;
import static com.homa.provider.domain.ProviderFixtures.nurul;
import static com.homa.provider.domain.ProviderFixtures.siti;
import static com.homa.provider.domain.ProviderFixtures.sitiAndNurul;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.provider.domain.exception.RuleViolation;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class TeamTest {

    private static void assertRefused(String rule, Runnable action) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(RuleViolation.class, e -> assertThat(e.rule()).isEqualTo(rule));
    }

    @Test
    @Tag("PRV-11")
    void aVerifiedHelperJoinsAsActive() {
        Team team = Team.empty().add(siti());

        assertThat(team.members()).singleElement().satisfies(m -> {
            assertThat(m.person().name()).isEqualTo("Siti");
            assertThat(m.status()).isEqualTo(Team.Status.ACTIVE);
        });
        assertThat(team.activeHelpers()).isEqualTo(1);
    }

    @Test
    @Tag("PRV-12")
    void ownerCanAlsoJoinTeamAsHelper() {
        // Azman sometimes joins jobs as a helper when Nurul is on leave.
        Team team = Team.empty().add(nurul()).addOwner(azman());

        assertThat(team.activeHelpers()).isEqualTo(2);
    }

    @Test
    @Tag("PRV-13")
    void onlyActiveHelpersCanBeReserved() {
        Team team = sitiAndNurul().deactivate("p-nurul", 1);

        assertThat(team.activeHelpers()).isEqualTo(1);
        assertThat(team.members()).extracting(Team.Member::status).containsExactly(Team.Status.ACTIVE, Team.Status.INACTIVE);
    }

    @Test
    @Tag("PRV-13")
    void deactivatedHelperCanBeReactivated() {
        // Nurul is deactivated for two weeks' leave and reactivated when she's back.
        Team team = sitiAndNurul().deactivate("p-nurul", 1).reactivate("p-nurul");

        assertThat(team.activeHelpers()).isEqualTo(2);
    }

    @Test
    @Tag("PRV-14")
    void removedHelperCannotBeReactivated() {
        Team team = sitiAndNurul().remove("p-nurul", 1);

        assertRefused("PRV-14", () -> team.reactivate("p-nurul"));
    }

    @Test
    @Tag("PRV-14")
    void removedHelperComesBackOnlyByBeingAddedAndVerifiedAgain() {
        Team team = sitiAndNurul().remove("p-nurul", 1);

        assertRefused("PRV-14", () -> team.add(nurul()));

        Person verifiedAgain = Person.helper("p-nurul-2", ProviderFixtures.nurulIdentity(), true, ProviderFixtures.TODAY);
        assertThat(team.add(verifiedAgain).activeHelpers()).isEqualTo(2);
    }

    @Test
    @Tag("PRV-15")
    void refusesDeactivationThatLeavesFewerActiveHelpersThanMinimum() {
        // If Kemas Home's minimum were 2 helpers, Azman couldn't deactivate Nurul until he lowered it to 1.
        assertRefused("PRV-15", () -> sitiAndNurul().deactivate("p-nurul", 2));
        assertThat(sitiAndNurul().deactivate("p-nurul", 1).activeHelpers()).isEqualTo(1);
    }

    @Test
    @Tag("PRV-15")
    void refusesRemovalThatLeavesFewerActiveHelpersThanMinimum() {
        assertRefused("PRV-15", () -> sitiAndNurul().remove("p-nurul", 2));
        assertThat(sitiAndNurul().remove("p-nurul", 1).activeHelpers()).isEqualTo(1);
    }

    @Test
    @Tag("PRV-15")
    void removingAnInactiveHelperNeverBreaksTheMinimum() {
        Team team = sitiAndNurul().deactivate("p-nurul", 1);

        assertThat(team.remove("p-nurul", 1).activeHelpers()).isEqualTo(1);
        assertThat(team.deactivate("p-nurul", 1).activeHelpers()).isEqualTo(1);
    }

    @Test
    @Tag("PRV-13")
    void refusesAHelperWhoIsNotInTheTeam() {
        assertRefused("PRV-13", () -> sitiAndNurul().deactivate("p-nobody", 1));
        assertRefused("PRV-13", () -> sitiAndNurul().remove("p-nobody", 1));
        assertRefused("PRV-13", () -> sitiAndNurul().reactivate("p-nobody"));
    }

    @Test
    @Tag("PRV-11")
    void aPersonCannotJoinTwice() {
        assertRefused("PRV-14", () -> Team.empty().add(siti()).add(siti()));
    }

    @Test
    @Tag("PRV-13")
    void changingOneHelperLeavesTheOthersAsTheyWere() {
        Team team = sitiAndNurul().deactivate("p-siti", 1);

        assertThat(team.members()).extracting(m -> m.person().id()).containsExactly("p-siti", "p-nurul");
        assertThat(team.members()).extracting(Team.Member::status).containsExactly(Team.Status.INACTIVE, Team.Status.ACTIVE);
    }

    @Test
    @Tag("PRV-3")
    void aMembersPersonCanBeUpdatedWithoutChangingTheirStatus() {
        Team team = sitiAndNurul().deactivate("p-nurul", 1);

        Team updated = team.update(ProviderFixtures.nurul().withPendingPhoto("new-face"));

        assertThat(updated.members().get(1).person().pendingPhotoId()).isEqualTo("new-face");
        assertThat(updated.members().get(1).status()).isEqualTo(Team.Status.INACTIVE);
        assertThat(updated.members().get(0)).isEqualTo(team.members().get(0));
        assertRefused("PRV-13", () -> team.update(Person.helper("p-other", ProviderFixtures.sitiIdentity(), true, ProviderFixtures.TODAY)));
    }
}
