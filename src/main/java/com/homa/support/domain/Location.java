package com.homa.support.domain;

/** Where a photo was taken, as a latitude and a longitude (REPORT-5, REPORT-8). */
public record Location(double latitude, double longitude) {

    public Location {
        if (latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180) {
            throw new IllegalArgumentException("That is not a place on Earth: " + latitude + ", " + longitude);
        }
    }
}
