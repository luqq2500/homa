package com.homa.reservation.domain;


public record CustomerId(String value) {

    public CustomerId {
        Texts.require(value, "The customer ID");
    }
}
