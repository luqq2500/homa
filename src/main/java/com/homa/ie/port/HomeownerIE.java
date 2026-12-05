package com.homa.ie.port;

/** An integration event published by the Homeowner context. */
public interface HomeownerIE extends IntegrationEvent {

    /** The homeowner the event is about. */
    String homeownerId();
}
