package com.homa.ie.port;

/** An integration event published by the Provider context. */
public interface ProviderIE extends IntegrationEvent {

    /** The provider the event is about. */
    String providerId();
}
