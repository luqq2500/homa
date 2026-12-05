package com.homa.reservation.domain;


public record HomeownerId(String value) {

    public HomeownerId {
        Texts.require(value, "The homeowner ID");
    }
}
