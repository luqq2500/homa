package com.homa.homeowner.domain;

/** Where a job is done: the home address with its city, and a note for whoever arrives, such as "Guardhouse: say unit B-12-3". */
public record HomeAddress(String address, String city, String arrivalNote) {

    public HomeAddress {
        Texts.require(address, "The home address");
        Texts.require(city, "The city");
        Texts.require(arrivalNote, "The arrival note");
    }
}
