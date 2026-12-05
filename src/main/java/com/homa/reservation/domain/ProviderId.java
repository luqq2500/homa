package com.homa.reservation.domain;


public record ProviderId(String value) {

    public ProviderId {
        Texts.require(value, "The provider ID");
    }
}
