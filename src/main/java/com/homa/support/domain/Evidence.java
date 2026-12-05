package com.homa.support.domain;

import java.util.Objects;
import java.util.Optional;

/** A photo, and where it was taken when that is known. A report, or an answer to one, can carry it (REPORT-3, REPORT-5). */
public record Evidence(String photo, Optional<Location> location) {

    public Evidence {
        if (photo == null || photo.isBlank()) {
            throw new IllegalArgumentException("A photo needs its key");
        }
        Objects.requireNonNull(location, "location");
    }

    public static Evidence photo(String photo) {
        return new Evidence(photo, Optional.empty());
    }

    public static Evidence photoAt(String photo, Location location) {
        return new Evidence(photo, Optional.of(location));
    }
}
