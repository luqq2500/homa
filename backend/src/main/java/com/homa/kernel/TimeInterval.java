package com.homa.kernel;

import java.time.Instant;

/** A start and an end. The start is in the interval; the end is not (Until). */
public record TimeInterval(Instant start, Instant end) {

    public TimeInterval {
        if (!start.isBefore(end)) {
            throw new IllegalArgumentException("A time interval must start before it ends");
        }
    }

    public boolean contains(Instant instant) {
        return !instant.isBefore(start) && instant.isBefore(end);
    }

    public boolean overlaps(TimeInterval other) {
        return start.isBefore(other.end) && other.start.isBefore(end);
    }
}
