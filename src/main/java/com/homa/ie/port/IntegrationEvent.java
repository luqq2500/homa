package com.homa.ie.port;

import java.time.Instant;

/**
 * What every integration event carries, whatever its context: who it is, and when it happened.
 *
 * <p>An event has no behaviour and holds only primitives, Strings and kernel types, never a domain object. The
 * {@code eventId} is how a handler recognises an event it has already handled, so a replay changes nothing.
 * Each context's own event interface, such as {@code ReservationIE}, extends this one.
 */
public interface IntegrationEvent {

    String eventId();

    Instant occurredAt();
}
