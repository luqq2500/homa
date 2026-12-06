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
import com.homa.provider.usecase.dto.RequestProfilePhotoUploadRequest;
import com.homa.provider.usecase.dto.RequestProfilePhotoUploadResponse;
import com.homa.provider.usecase.exception.PersonNotFound;
import com.homa.provider.usecase.exception.PhotoNotUploaded;
import com.homa.provider.usecase.exception.ProviderNotFound;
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
        world.media.uploaded("photos/azman-1");
        String photo = world.theProviderUploadsAPhotoOf(azman);

        ReplaceProfilePhotoResponse response =
                world.photoReplacer.replace(new ReplaceProfilePhotoRequest(GOOGLE, AZMAN, azman, photo));

        assertThat(response.replaced()).isTrue();
        assertThat(person(azman).photo()).isEqualTo(new PhotoRef(photo));
        assertThat(person(azman).pendingPhoto()).isEmpty();
        assertThat(world.verification.photosChecked()).containsExactly(new PhotoRef(photo));
        assertThat(world.media.has(photo)).isTrue();
        assertThat(world.media.has("photos/azman-1")).isFalse();
    }

    @Test
    @Tag("SETUP-4")
    void aNewPhotoThatIsNotVerifiedLeavesTheOldPhotoInUse() {
        String azman = world.azmanOpensKemasHome().personId();
        world.media.uploaded("photos/azman-1");
        String photo = world.theProviderUploadsAPhotoOf(azman);
        world.verification.faceWillNotMatch();

        ReplaceProfilePhotoResponse response =
                world.photoReplacer.replace(new ReplaceProfilePhotoRequest(GOOGLE, AZMAN, azman, photo));

        assertThat(response.replaced()).isFalse();
        assertThat(person(azman).photo()).isEqualTo(new PhotoRef("photos/azman-1"));
        assertThat(person(azman).pendingPhoto()).isEmpty();
        assertThat(world.media.has(photo)).isFalse();
        assertThat(world.media.has("photos/azman-1")).isTrue();
    }

    @Test
    @Tag("SETUP-4")
    void theProviderCanReplaceAHelpersPhoto() {
        world.azmanOpensKemasHome();
        String siti = world.azmanAddsSiti();

        String photo = world.theProviderUploadsAPhotoOf(siti);

        world.photoReplacer.replace(new ReplaceProfilePhotoRequest(GOOGLE, AZMAN, siti, photo));

        assertThat(person(siti).photo()).isEqualTo(new PhotoRef(photo));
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

    @Test
    @Tag("SETUP-4")
    void aPhotoThatWasNeverUploadedCannotReplaceTheOldOne() {
        String azman = world.azmanOpensKemasHome().personId();
        String slotOnly = world.photoUploader
                .requestUpload(new RequestProfilePhotoUploadRequest(GOOGLE, AZMAN, azman, "image/jpeg", 200_000))
                .key();

        assertThatThrownBy(() -> world.photoReplacer.replace(
                        new ReplaceProfilePhotoRequest(GOOGLE, AZMAN, azman, slotOnly)))
                .isInstanceOf(PhotoNotUploaded.class)
                .hasMessage("Upload the new photo for this person before replacing the old one");
        assertThatThrownBy(() -> world.photoReplacer.replace(
                        new ReplaceProfilePhotoRequest(GOOGLE, AZMAN, azman, "person/" + azman + "/made-up")))
                .isInstanceOf(PhotoNotUploaded.class);
        assertThat(person(azman).photo()).isEqualTo(new PhotoRef("photos/azman-1"));
        assertThat(world.verification.photosChecked()).isEmpty();
    }

    @Test
    @Tag("SETUP-4")
    void aPhotoUploadedForAnotherPersonCannotReplaceThisOnesPhoto() {
        String azman = world.azmanOpensKemasHome().personId();
        String siti = world.azmanAddsSiti();
        String sitisPhoto = world.theProviderUploadsAPhotoOf(siti);

        assertThatThrownBy(() -> world.photoReplacer.replace(
                        new ReplaceProfilePhotoRequest(GOOGLE, AZMAN, azman, sitisPhoto)))
                .isInstanceOf(PhotoNotUploaded.class);
    }

    @Test
    @Tag("SETUP-4")
    void theProviderIsGivenAPlaceToUploadAPhotoOnlyForSomeoneOnTheTeam() {
        String azman = world.azmanOpensKemasHome().personId();

        RequestProfilePhotoUploadResponse slot = world.photoUploader.requestUpload(
                new RequestProfilePhotoUploadRequest(GOOGLE, AZMAN, azman, "image/png", 200_000));

        assertThat(slot.key()).startsWith("person/" + azman + "/");
        assertThat(slot.uploadUrl()).endsWith(slot.key());
        assertThat(slot.contentType()).isEqualTo("image/png");
        assertThat(slot.expiresAt()).isEqualTo(InMemoryMediaStore.SLOT_EXPIRES);
        assertThatThrownBy(() -> world.photoUploader.requestUpload(
                        new RequestProfilePhotoUploadRequest(GOOGLE, AZMAN, "stranger", "image/png", 200_000)))
                .isInstanceOf(PersonNotFound.class)
                .hasMessage("That person is not on this provider's team");
        assertThatThrownBy(() -> world.photoUploader.requestUpload(
                        new RequestProfilePhotoUploadRequest(GOOGLE, "google-nobody", azman, "image/png", 200_000)))
                .isInstanceOf(ProviderNotFound.class);
    }

    @Test
    @Tag("SETUP-4")
    void aFileThatIsNotAPhotoIsRefused() {
        String azman = world.azmanOpensKemasHome().personId();

        assertThatThrownBy(() -> world.photoUploader.requestUpload(
                        new RequestProfilePhotoUploadRequest(GOOGLE, AZMAN, azman, "application/pdf", 200_000)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("A photo is a JPEG, PNG, WebP or HEIC image");
    }
}
