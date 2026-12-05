package com.homa.reservation.domain;

/** Where the job is, as the customer gave it: the address, its city and the note for arriving (RES-1). */
public record HomeAddress(String address, String city, String arrivalNote) {

    public HomeAddress {
        address = required(address, "The home address");
        city = required(city, "The city");
        arrivalNote = required(arrivalNote, "The arrival note");
    }

    private static String required(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " is required");
        }
        return value;
    }
}
