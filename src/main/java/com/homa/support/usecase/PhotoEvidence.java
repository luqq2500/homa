package com.homa.support.usecase;

import com.homa.support.domain.Evidence;
import com.homa.support.domain.Location;
import com.homa.support.usecase.exception.PhotoNotUploaded;
import com.homa.support.usecase.port.out.MediaStore;
import java.util.Optional;

/** Reads the optional photo and location of a request into the evidence a report or an answer carries. */
final class PhotoEvidence {

    private PhotoEvidence() {}

    /** A photo quoted must be a file uploaded for this reservation, not a key made up or taken from another one. */
    static void requireUploaded(MediaStore media, String reservationId, String photo) {
        if (photo != null && !media.holds(reservationId, photo)) {
            throw new PhotoNotUploaded("Upload the photo for this reservation before sending it with the report");
        }
    }

    static Optional<Evidence> of(String photo, Double latitude, Double longitude) {
        if (photo == null) {
            return Optional.empty();
        }
        return Optional.of(locationOf(latitude, longitude)
                .map(location -> Evidence.photoAt(photo, location))
                .orElseGet(() -> Evidence.photo(photo)));
    }

    private static Optional<Location> locationOf(Double latitude, Double longitude) {
        if ((latitude == null) != (longitude == null)) {
            throw new IllegalArgumentException("A location needs both a latitude and a longitude");
        }
        return latitude == null ? Optional.empty() : Optional.of(new Location(latitude, longitude));
    }
}
