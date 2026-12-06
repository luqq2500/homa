package com.homa.provider.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.ie.events.ProviderSuspendedIE;
import com.homa.ie.events.ProviderSuspensionLiftedIE;
import com.homa.ie.events.ProviderTermsChangedIE;
import com.homa.provider.domain.Gallery;
import com.homa.provider.domain.exception.RuleViolation;
import com.homa.provider.usecase.dto.GalleryPhotoAdditionRequest;
import com.homa.provider.usecase.dto.GalleryPhotoMoveRequest;
import com.homa.provider.usecase.dto.GalleryPhotoRemovalRequest;
import com.homa.provider.usecase.dto.GalleryPhotoReplacementRequest;
import com.homa.provider.usecase.dto.SupportPhotoRemovalRequest;
import com.homa.provider.usecase.exception.ProviderNotFound;
import com.homa.provider.usecase.ie.HandleProviderSuspendedIE;
import com.homa.provider.usecase.ie.HandleProviderSuspensionLiftedIE;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class SuspensionAndGalleryUseCasesTest {

    private final ProviderWorld world = new ProviderWorld();

    private void kemasHomeWithTwelvePhotos() {
        world.kemasHome();
        world.galleries.put("kemas-home", new Gallery(java.util.stream.IntStream.rangeClosed(1, 12).mapToObj(i -> "photo-" + i).toList()));
    }

    // ---- suspension (RPT-12) ----------------------------------------------------------------------------------

    @Test
    @Tag("RPT-12")
    void marksSuspendedAndPublishesNotReservable() {
        world.kemasHome();
        world.withSitiAndNurul();
        world.withOffering(1);

        new HandleProviderSuspendedIE(world.providerRepository, world.terms)
                .handle(new ProviderSuspendedIE(UUID.randomUUID(), ProviderWorld.NOW, "kemas-home", "report-1"));

        assertThat(world.providers.get("kemas-home").suspended()).isTrue();
        assertThat(world.onlyPublished(ProviderTermsChangedIE.class).reservable()).isFalse();
    }

    @Test
    @Tag("RPT-12")
    void clearsSuspensionAndRepublishesReservableTerms() {
        // Azman explains on Friday, Support lifts it, and Kemas Home shows in search again straight away.
        world.providers.put("kemas-home", world.kemasHome().suspend());
        world.withSitiAndNurul();
        world.withOffering(1);

        new HandleProviderSuspensionLiftedIE(world.providerRepository, world.terms)
                .handle(new ProviderSuspensionLiftedIE(UUID.randomUUID(), ProviderWorld.NOW, "kemas-home"));

        assertThat(world.providers.get("kemas-home").suspended()).isFalse();
        assertThat(world.onlyPublished(ProviderTermsChangedIE.class).reservable()).isTrue();
    }

    @Test
    @Tag("RPT-12")
    void aSuspensionOfAnUnknownProviderChangesNothing() {
        new HandleProviderSuspendedIE(world.providerRepository, world.terms)
                .handle(new ProviderSuspendedIE(UUID.randomUUID(), ProviderWorld.NOW, "nobody", "report-1"));
        new HandleProviderSuspensionLiftedIE(world.providerRepository, world.terms)
                .handle(new ProviderSuspensionLiftedIE(UUID.randomUUID(), ProviderWorld.NOW, "nobody"));

        assertThat(world.providers).isEmpty();
        assertThat(world.events).isEmpty();
    }

    // ---- gallery (GAL-1 to GAL-3, SUP-8) ----------------------------------------------------------------------

    @Test
    @Tag("GAL-1")
    @Tag("GAL-3")
    void storesThePhotoInMediaStoreAndAddsItToTheGallery() {
        kemasHomeWithTwelvePhotos();

        String photoId = new AddGalleryPhoto(world.providerRepository, world.galleryRepository, world.mediaStore)
                .add(new GalleryPhotoAdditionRequest("kemas-home", "upload-1")).photoId();

        assertThat(world.keptMedia).containsEntry(photoId, "upload-1");
        assertThat(world.galleries.get("kemas-home").photos()).hasSize(13).endsWith(photoId);
    }

    @Test
    @Tag("GAL-1")
    void refusesA16thPhotoAndStoresNothing() {
        world.kemasHome();
        world.galleries.put("kemas-home", new Gallery(java.util.stream.IntStream.rangeClosed(1, 15).mapToObj(i -> "photo-" + i).toList()));

        assertThatThrownBy(() -> new AddGalleryPhoto(world.providerRepository, world.galleryRepository, world.mediaStore)
                        .add(new GalleryPhotoAdditionRequest("kemas-home", "upload-16")))
                .isInstanceOfSatisfying(RuleViolation.class, e -> assertThat(e.rule()).isEqualTo("GAL-1"));

        assertThat(world.keptMedia).isEmpty();
        assertThat(world.galleries.get("kemas-home").photos()).hasSize(15);
    }

    @Test
    @Tag("GAL-3")
    void addsWhileTheProviderIsSuspended() {
        world.providers.put("kemas-home", world.kemasHome().suspend());

        new AddGalleryPhoto(world.providerRepository, world.galleryRepository, world.mediaStore)
                .add(new GalleryPhotoAdditionRequest("kemas-home", "upload-1"));

        assertThat(world.galleries.get("kemas-home").photos()).hasSize(1);
    }

    @Test
    @Tag("GAL-3")
    void aPhotoCannotBeAddedToAProviderThatDoesNotExist() {
        assertThatThrownBy(() -> new AddGalleryPhoto(world.providerRepository, world.galleryRepository, world.mediaStore)
                        .add(new GalleryPhotoAdditionRequest("nobody", "upload-1")))
                .isInstanceOf(ProviderNotFound.class);
        assertThat(world.keptMedia).isEmpty();
    }

    @Test
    @Tag("GAL-3")
    void storesTheNewPhotoTakesTheOldOnesPlaceAndDeletesTheOldFile() {
        // Azman replaces an old bathroom photo with one from last Saturday.
        kemasHomeWithTwelvePhotos();

        String newId = new ReplaceGalleryPhoto(world.providerRepository, world.galleryRepository, world.mediaStore)
                .replace(new GalleryPhotoReplacementRequest("kemas-home", "photo-3", "upload-saturday")).photoId();

        assertThat(world.keptMedia).containsEntry(newId, "upload-saturday");
        assertThat(world.galleries.get("kemas-home").photos()).hasSize(12).containsSequence("photo-2", newId, "photo-4").doesNotContain("photo-3");
        assertThat(world.deletedMedia).containsExactly("photo-3");
    }

    @Test
    @Tag("GAL-3")
    void replacingAPhotoThatIsNotInTheGalleryStoresNothing() {
        kemasHomeWithTwelvePhotos();

        assertThatThrownBy(() -> new ReplaceGalleryPhoto(world.providerRepository, world.galleryRepository, world.mediaStore)
                        .replace(new GalleryPhotoReplacementRequest("kemas-home", "other", "upload")))
                .isInstanceOf(RuleViolation.class);

        assertThat(world.keptMedia).isEmpty();
        assertThat(world.deletedMedia).isEmpty();
    }

    @Test
    @Tag("GAL-3")
    void removesThePhotoAndDeletesItsFile() {
        kemasHomeWithTwelvePhotos();

        var response = new RemoveGalleryPhoto(world.providerRepository, world.galleryRepository, world.mediaStore)
                .remove(new GalleryPhotoRemovalRequest("kemas-home", "photo-5"));

        assertThat(response.photos()).isEqualTo(11);
        assertThat(world.galleries.get("kemas-home").photos()).doesNotContain("photo-5");
        assertThat(world.deletedMedia).containsExactly("photo-5");
    }

    @Test
    @Tag("GAL-3")
    void removingAPhotoThatIsNotInTheGalleryDeletesNothing() {
        kemasHomeWithTwelvePhotos();

        assertThatThrownBy(() -> new RemoveGalleryPhoto(world.providerRepository, world.galleryRepository, world.mediaStore)
                        .remove(new GalleryPhotoRemovalRequest("kemas-home", "other")))
                .isInstanceOf(RuleViolation.class);

        assertThat(world.deletedMedia).isEmpty();
        assertThat(world.galleries.get("kemas-home").photos()).hasSize(12);
    }

    @Test
    @Tag("GAL-2")
    void savesTheOrderTheProviderSet() {
        // Azman moves his best kitchen photo to the front.
        world.kemasHome();
        world.galleries.put("kemas-home", new Gallery(List.of("bathroom", "laundry", "kitchen")));

        var response = new OrderGalleryPhotos(world.providerRepository, world.galleryRepository)
                .move(new GalleryPhotoMoveRequest("kemas-home", "kitchen", 0));

        assertThat(response.photoIds()).containsExactly("kitchen", "bathroom", "laundry");
        assertThat(world.galleries.get("kemas-home").photos()).containsExactly("kitchen", "bathroom", "laundry");
    }

    @Test
    @Tag("SUP-8")
    @Tag("GAL-4")
    void removesAPhotoFromAnyProvidersGallery() {
        // Support removes a Kemas Home photo that shows a customer's house number.
        kemasHomeWithTwelvePhotos();

        var response = new RemoveGalleryPhotoAsSupport(world.providerRepository, world.galleryRepository, world.mediaStore)
                .remove(new SupportPhotoRemovalRequest("kemas-home", "photo-7"));

        assertThat(response.photos()).isEqualTo(11);
        assertThat(world.galleries.get("kemas-home").photos()).doesNotContain("photo-7");
        assertThat(world.deletedMedia).containsExactly("photo-7");
        assertThat(world.notifications).isEmpty();
    }

    @Test
    @Tag("SUP-8")
    void supportCannotRemoveAPhotoThatIsNotThere() {
        kemasHomeWithTwelvePhotos();

        assertThatThrownBy(() -> new RemoveGalleryPhotoAsSupport(world.providerRepository, world.galleryRepository, world.mediaStore)
                        .remove(new SupportPhotoRemovalRequest("kemas-home", "other")))
                .isInstanceOf(RuleViolation.class);
        assertThatThrownBy(() -> new RemoveGalleryPhotoAsSupport(world.providerRepository, world.galleryRepository, world.mediaStore)
                        .remove(new SupportPhotoRemovalRequest("nobody", "photo-1")))
                .isInstanceOf(ProviderNotFound.class);
        assertThat(world.deletedMedia).isEmpty();
    }
}
