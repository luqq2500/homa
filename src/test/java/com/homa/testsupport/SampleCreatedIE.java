package com.homa.testsupport;

import com.homa.ie.port.IntegrationEvent;
import com.homa.kernel.Money;
import com.homa.kernel.TimeInterval;
import java.time.Instant;

/** A stand-in integration event: plain data, with a kernel Money and TimeInterval to prove they survive the outbox. */
public record SampleCreatedIE(String eventId, Instant occurredAt, Money amount, TimeInterval window)
        implements IntegrationEvent {

    public static SampleCreatedIE of(String eventId, Instant occurredAt) {
        return new SampleCreatedIE(
                eventId,
                occurredAt,
                Money.ofRinggit(220),
                new TimeInterval(occurredAt, occurredAt.plusSeconds(4 * 3_600)));
    }
}
