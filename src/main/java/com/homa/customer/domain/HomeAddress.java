package com.homa.customer.domain;

/** Where a job is done: the home address with its city, and a note for whoever arrives, such as "Guardhouse: say unit B-12-3". */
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
