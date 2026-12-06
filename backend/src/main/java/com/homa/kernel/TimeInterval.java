package com.homa.kernel;

import java.time.Instant;

/**
 * A start and an end, half-open: it includes its start and excludes its end, so a limit <em>until</em> a time has
 * ended at that time exactly. Used for job time, holds, the Protection Window and working hours.
 */
public record TimeInterval(Instant start, Instant end) {

    public TimeInterval {
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("An interval must end after it starts: " + start + " to " + end);
        }
    }

    public boolean contains(Instant instant) {
        return !instant.isBefore(start) && instant.isBefore(end);
    }

    /** Two intervals overlap only when they share time; touching at one instant is not sharing. */
    public boolean overlaps(TimeInterval other) {
        return start.isBefore(other.end) && other.start.isBefore(end);
    }
}
