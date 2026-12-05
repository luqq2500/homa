package com.homa.testsupport;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** A clock that tells the time the test says it is. */
public final class SettableClock extends Clock {

    public static final Instant START = Instant.parse("2026-12-07T12:00:00Z");

    private Instant now;

    public SettableClock(Instant now) {
        this.now = now;
    }

    public static SettableClock atStart() {
        return new SettableClock(START);
    }

    public void advance(Duration by) {
        now = now.plus(by);
    }

    @Override
    public Instant instant() {
        return now;
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return this;
    }
}
