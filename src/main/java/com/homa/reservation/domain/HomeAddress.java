package com.homa.reservation.domain;

/** Where the job is, as the homeowner gave it: the address, its city and the note for arriving (RES-1). */
public record HomeAddress(String address, String city, String arrivalNote) {

    public HomeAddress {
        Texts.require(address, "The home address");
        Texts.require(city, "The city");
        Texts.require(arrivalNote, "The arrival note");
    }
}
