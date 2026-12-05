package com.homa.reservation.domain;

/** Where the job is, as the customer gave it: the address, its city and the note for arriving (RES-1). */
public record HomeAddress(String address, String city, String arrivalNote) {

    /** What the address and the arrival note say once they were removed: only the city stays. */
    public static final String REMOVED = "Removed";

    /** The address of a reservation whose personal data was removed. The city stays: it says nothing about who lives where. */
    public static HomeAddress removed(String city) {
        return new HomeAddress(REMOVED, city, REMOVED);
    }

    public boolean isRemoved() {
        return REMOVED.equals(address);
    }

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
