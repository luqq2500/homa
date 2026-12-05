package com.homa.reservation.domain;

/** Where the job is, as the customer gave it: the address, its city and the note for arriving (RES-1). */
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
