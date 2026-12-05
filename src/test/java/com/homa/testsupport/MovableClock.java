package com.homa.testsupport;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** The time as it really is, until a test moves it: then the real time plus how far it was moved. */
public final class MovableClock extends Clock {

    private volatile Duration moved = Duration.ZERO;

    /** From now on the time is {@code wanted} (and goes on running from there). */
    public void moveTo(Instant wanted) {
        moved = Duration.between(Instant.now(), wanted);
    }

    /** The time is the real time again. */
    public void reset() {
        moved = Duration.ZERO;
    }

    @Override
    public Instant instant() {
        return Instant.now().plus(moved);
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
