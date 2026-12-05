package com.homa.ie.port;

/** An integration event published by the Customer context. */
public interface CustomerIE extends IntegrationEvent {

    /** The customer the event is about. */
    String customerId();
}
