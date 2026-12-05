package com.homa.customer.domain;

/** Where a job is done: the home address with its city, and a note for whoever arrives, such as "Guardhouse: say unit B-12-3". */
public record HomeAddress(String address, String city, String arrivalNote) {

    public HomeAddress {
        if (address == null || address.isBlank()) {
            throw new IllegalArgumentException("The home address is required");
        }
        if (city == null || city.isBlank()) {
            throw new IllegalArgumentException("The city is required");
        }
        if (arrivalNote == null || arrivalNote.isBlank()) {
            throw new IllegalArgumentException("The arrival note is required");
        }
    }
}
