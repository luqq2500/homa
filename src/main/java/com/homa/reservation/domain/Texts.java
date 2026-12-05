package com.homa.reservation.domain;

/** The one check every text value shares. */
final class Texts {

    private Texts() {}

    static void require(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " is required");
        }
    }
}
