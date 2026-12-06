package com.homa.ie.port;

import java.time.Instant;
import java.util.UUID;

/**
 * What every integration event carries besides its own data (plan §3.3): who it is, so a handler can ignore an event it
 * has already processed, and when it happened. Events carry primitives, Strings and kernel types only.
 */
public interface IntegrationEvent {

    UUID eventId();

    Instant occurredAt();
}
