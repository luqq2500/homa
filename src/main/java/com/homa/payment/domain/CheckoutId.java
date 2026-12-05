package com.homa.payment.domain;

/** The checkout a payment is for. A checkout and the reservation it becomes share one ID. */
public record CheckoutId(String value) {

    public CheckoutId {
        Texts.require(value, "The checkout ID");
    }
}
