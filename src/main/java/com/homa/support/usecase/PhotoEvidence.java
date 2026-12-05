package com.homa.support.usecase;

import com.homa.support.domain.Evidence;
import com.homa.support.domain.Location;
import java.util.Optional;

/** Reads the optional photo and location of a request into the evidence a report or an answer carries. */
final class PhotoEvidence {

    private PhotoEvidence() {}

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
