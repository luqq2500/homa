package com.homa.ie.port;

/** An integration event published by the Payment context. */
public interface PaymentIE extends IntegrationEvent {

    /** The checkout the payment is for. A checkout and the reservation it becomes share one ID. */
    String checkoutId();
}
