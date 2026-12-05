package com.homa.provider.usecase;

import static com.homa.provider.usecase.ProviderWorld.AZMAN;
import static com.homa.provider.usecase.ProviderWorld.GOOGLE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.provider.domain.CheckBuilder;
import com.homa.provider.domain.Person;
import com.homa.provider.domain.PersonId;
import com.homa.provider.domain.PhotoRef;
import com.homa.provider.domain.Provider;
import com.homa.provider.domain.SignInProvider;
import com.homa.provider.domain.SignInSubject;
import com.homa.provider.usecase.dto.RemoveHelperRequest;
import com.homa.provider.usecase.dto.ReplaceProfilePhotoRequest;
import com.homa.provider.usecase.dto.ReplaceProfilePhotoResponse;
import com.homa.provider.usecase.exception.PersonNotFound;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ReplaceProfilePhotoTest {

    private final ProviderWorld world = new ProviderWorld();

    private Person person(String id) {
        return world.persons.findById(new PersonId(id)).orElseThrow();
    }

    @Test
    @Tag("SETUP-4")
    void aNewPhotoThatIsVerifiedReplacesTheOldOne() {
        String azman = world.azmanOpensKemasHome().personId();

        ReplaceProfilePhotoResponse response = world.photoReplacer.replace(
                new ReplaceProfilePhotoRequest(GOOGLE, AZMAN, azman, "photos/azman-2"));

        assertThat(response.replaced()).isTrue();
        assertThat(person(azman).photo()).isEqualTo(new PhotoRef("photos/azman-2"));
        assertThat(person(azman).pendingPhoto()).isEmpty();
        assertThat(world.verification.photosChecked()).containsExactly(new PhotoRef("photos/azman-2"));
    }

    @Test
    @Tag("SETUP-4")
    void aNewPhotoThatIsNotVerifiedLeavesTheOldPhotoInUse() {
        String azman = world.azmanOpensKemasHome().personId();
        world.verification.faceWillNotMatch();

        ReplaceProfilePhotoResponse response = world.photoReplacer.replace(
                new ReplaceProfilePhotoRequest(GOOGLE, AZMAN, azman, "photos/someone-else"));

        assertThat(response.replaced()).isFalse();
        assertThat(person(azman).photo()).isEqualTo(new PhotoRef("photos/azman-1"));
        assertThat(person(azman).pendingPhoto()).isEmpty();
    }

    @Test
    @Tag("SETUP-4")
    void theProviderCanReplaceAHelpersPhoto() {
        world.azmanOpensKemasHome();
        String siti = world.azmanAddsSiti();

        world.photoReplacer.replace(new ReplaceProfilePhotoRequest(GOOGLE, AZMAN, siti, "photos/siti-2"));

        assertThat(person(siti).photo()).isEqualTo(new PhotoRef("photos/siti-2"));
    }

    @Test
    @Tag("SETUP-4")
    void aPersonWhoIsNotOnTheTeamCannotHavePhotoReplaced() {
        world.azmanOpensKemasHome();
        world.verification.finished("v-other", CheckBuilder.nurul().build());
        // Nurul is verified for another provider, so she is known to Homa but not on Kemas Home's team.
        String nurulElsewhere = new PersonVerifier(world.verification, world.persons, world.clock)
                .verify("v-other")
                .id()
                .value();

        assertThatThrownBy(() -> world.photoReplacer.replace(
                        new ReplaceProfilePhotoRequest(GOOGLE, AZMAN, nurulElsewhere, "photos/x")))
                .isInstanceOf(PersonNotFound.class)
                .hasMessage("That person is not on this provider's team");
        assertThat(person(nurulElsewhere).photo()).isEqualTo(new PhotoRef("photos/nurul-1"));
    }

    @Test
    @Tag("SETUP-4")
    void aRemovedHelpersPhotoCannotBeReplaced() {
        world.azmanOpensKemasHome();
        String siti = world.azmanAddsSiti();
        world.helperRemover.remove(new RemoveHelperRequest(GOOGLE, AZMAN, siti));

        assertThatThrownBy(() -> world.photoReplacer.replace(
                        new ReplaceProfilePhotoRequest(GOOGLE, AZMAN, siti, "photos/siti-2")))
                .isInstanceOf(PersonNotFound.class);
    }

    @Test
    @Tag("SETUP-4")
    void aTeamMemberWhoseRecordIsMissingIsNotFound() {
        world.azmanOpensKemasHome();
        Provider kemasHome = world.providers.findBySignInSubject(new SignInSubject(SignInProvider.GOOGLE, AZMAN)).orElseThrow();
        kemasHome.addHelper(new PersonId("ghost"));
        world.providers.save(kemasHome);

        assertThatThrownBy(() -> world.photoReplacer.replace(
                        new ReplaceProfilePhotoRequest(GOOGLE, AZMAN, "ghost", "photos/ghost")))
                .isInstanceOf(PersonNotFound.class)
                .hasMessage("That person is not known");
    }
}
