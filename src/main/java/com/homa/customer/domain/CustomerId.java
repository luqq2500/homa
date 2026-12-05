package com.homa.customer.domain;

import java.util.UUID;

public record CustomerId(String value) {

    public CustomerId {
        Texts.require(value, "The customer ID");
    }

    public static CustomerId generate() {
        return new CustomerId(UUID.randomUUID().toString());
    }
}
