package com.homa.provider.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.provider.domain.exception.RuleViolation;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class GalleryTest {

    private static Gallery photos(int count) {
        return new Gallery(IntStream.rangeClosed(1, count).mapToObj(i -> "photo-" + i).toList());
    }

    @Test
    @Tag("GAL-1")
    void holdsUpToFifteenPhotos() {
        // Kemas Home has 12 photos of kitchens and bathrooms. Azman can add 3 more.
        Gallery gallery = photos(12).add("photo-13").add("photo-14").add("photo-15");

        assertThat(gallery.photos()).hasSize(15);
    }

    @Test
    @Tag("GAL-1")
    void refusesA16thPhoto() {
        assertThatThrownBy(() -> photos(15).add("photo-16"))
                .isInstanceOfSatisfying(RuleViolation.class, e -> assertThat(e.rule()).isEqualTo("GAL-1"));
    }

    @Test
    @Tag("GAL-1")
    void aGalleryCannotBeBuiltWithMoreThanFifteenPhotos() {
        assertThatThrownBy(() -> photos(16)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @Tag("GAL-2")
    void showsPhotosInTheOrderTheProviderSet() {
        Gallery gallery = Gallery.empty().add("kitchen").add("bathroom").add("laundry");

        assertThat(gallery.photos()).containsExactly("kitchen", "bathroom", "laundry");
    }

    @Test
    @Tag("GAL-2")
    void aNewPhotoGoesLastUntilTheProviderMovesIt() {
        Gallery gallery = photos(3).add("new");

        assertThat(gallery.photos()).containsExactly("photo-1", "photo-2", "photo-3", "new");
        assertThat(gallery.moveToFront("new").photos()).containsExactly("new", "photo-1", "photo-2", "photo-3");
    }

    @Test
    @Tag("GAL-2")
    void movesAPhotoToTheFront() {
        // Azman moves his best kitchen photo to the front.
        Gallery gallery = Gallery.empty().add("bathroom").add("laundry").add("kitchen").moveToFront("kitchen");

        assertThat(gallery.photos()).containsExactly("kitchen", "bathroom", "laundry");
    }

    @Test
    @Tag("GAL-2")
    void movesAPhotoToAnyPlace() {
        Gallery gallery = photos(4);

        assertThat(gallery.move("photo-1", 2).photos()).containsExactly("photo-2", "photo-3", "photo-1", "photo-4");
        assertThat(gallery.move("photo-1", 3).photos()).containsExactly("photo-2", "photo-3", "photo-4", "photo-1");
        assertThat(gallery.move("photo-4", 1).photos()).containsExactly("photo-1", "photo-4", "photo-2", "photo-3");
        assertThat(gallery.move("photo-2", 1).photos()).containsExactly("photo-1", "photo-2", "photo-3", "photo-4");
    }

    @Test
    @Tag("GAL-2")
    void refusesAPlaceThatTheGalleryDoesNotHave() {
        assertThatThrownBy(() -> photos(3).move("photo-1", 3)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> photos(3).move("photo-1", -1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @Tag("GAL-3")
    void removesAPhotoAndKeepsTheOrderOfTheRest() {
        assertThat(photos(4).remove("photo-2").photos()).containsExactly("photo-1", "photo-3", "photo-4");
        assertThat(photos(1).remove("photo-1").photos()).isEmpty();
    }

    @Test
    @Tag("GAL-3")
    void replacesAPhotoInItsPlace() {
        // Azman replaces an old bathroom photo with one from last Saturday.
        Gallery gallery = photos(3).replace("photo-2", "last-saturday");

        assertThat(gallery.photos()).containsExactly("photo-1", "last-saturday", "photo-3");
    }

    @Test
    @Tag("GAL-1")
    @Tag("GAL-3")
    void replacesAPhotoWhenFull() {
        Gallery gallery = photos(15).replace("photo-15", "newer");

        assertThat(gallery.photos()).hasSize(15).endsWith("newer");
    }

    @Test
    @Tag("GAL-3")
    void refusesToRemoveOrMoveAPhotoThatIsNotInTheGallery() {
        Gallery gallery = photos(2);

        assertThatThrownBy(() -> gallery.remove("other")).isInstanceOfSatisfying(RuleViolation.class, e -> assertThat(e.rule()).isEqualTo("GAL-3"));
        assertThatThrownBy(() -> gallery.replace("other", "new")).isInstanceOf(RuleViolation.class);
        assertThatThrownBy(() -> gallery.move("other", 0)).isInstanceOf(RuleViolation.class);
        assertThatThrownBy(() -> gallery.moveToFront("other")).isInstanceOf(RuleViolation.class);
    }

    @Test
    @Tag("GAL-2")
    void aGalleryKeepsItsOwnCopyOfThePhotos() {
        List<String> source = new ArrayList<>(List.of("a", "b"));
        Gallery gallery = new Gallery(source);

        source.add("c");

        assertThat(gallery.photos()).containsExactly("a", "b");
        assertThatThrownBy(() -> gallery.photos().add("c")).isInstanceOf(UnsupportedOperationException.class);
    }
}
