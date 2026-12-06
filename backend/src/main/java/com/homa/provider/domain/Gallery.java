package com.homa.provider.domain;

import com.homa.provider.domain.exception.RuleViolation;
import java.util.ArrayList;
import java.util.List;

/**
 * A provider's photos, in the order the provider set (GAL-2), at most {@value #MAX_PHOTOS} (GAL-1, the Homa-set value
 * "Gallery photos"). The provider adds, removes, replaces and reorders them at any time (GAL-3), and Support can remove
 * any photo (SUP-8); neither needs a state of the provider.
 */
public record Gallery(List<String> photos) {

    public static final int MAX_PHOTOS = 15;

    public Gallery {
        photos = List.copyOf(photos);
        if (photos.size() > MAX_PHOTOS) {
            throw new IllegalArgumentException("A gallery holds at most " + MAX_PHOTOS + " photos");
        }
    }

    public static Gallery empty() {
        return new Gallery(List.of());
    }

    /** A new photo goes last; the provider then moves it (GAL-2). */
    public Gallery add(String photoId) {
        if (photos.size() >= MAX_PHOTOS) {
            throw new RuleViolation("GAL-1", "A gallery shows up to " + MAX_PHOTOS + " photos");
        }
        List<String> next = new ArrayList<>(photos);
        next.add(photoId);
        return new Gallery(next);
    }

    public Gallery remove(String photoId) {
        int index = indexOf(photoId);
        List<String> next = new ArrayList<>(photos);
        next.remove(index);
        return new Gallery(next);
    }

    /** The new photo takes the old photo's place. */
    public Gallery replace(String oldPhotoId, String newPhotoId) {
        int index = indexOf(oldPhotoId);
        List<String> next = new ArrayList<>(photos);
        next.set(index, newPhotoId);
        return new Gallery(next);
    }

    /** Puts the photo at a place, counted from 0 (the first place is shown first on the provider's page). */
    public Gallery move(String photoId, int place) {
        int index = indexOf(photoId);
        if (place < 0 || place >= photos.size()) {
            throw new IllegalArgumentException("There is no place " + place + " in a gallery of " + photos.size());
        }
        List<String> next = new ArrayList<>(photos);
        next.remove(index);
        next.add(place, photoId);
        return new Gallery(next);
    }

    public Gallery moveToFront(String photoId) {
        return move(photoId, 0);
    }

    private int indexOf(String photoId) {
        int index = photos.indexOf(photoId);
        if (index < 0) {
            throw new RuleViolation("GAL-3", "Photo " + photoId + " is not in the gallery");
        }
        return index;
    }
}
