package com.homa.shared.outbox;

import com.homa.ie.port.IntegrationEvent;
import com.homa.kernel.Money;
import java.time.Instant;
import java.util.UUID;

/** An event for the outbox tests. */
public record SomethingHappenedIE(UUID eventId, Instant occurredAt, String what, Money amount) implements IntegrationEvent {

    public static SomethingHappenedIE of(String what) {
        return new SomethingHappenedIE(UUID.randomUUID(), Instant.parse("2026-12-12T02:00:00Z"), what, Money.ofSen(18590));
    }
}
