package com.homa.kernel;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * A stretch of time from {@code start} up to, but not including, {@code end}.
 *
 * <p>The end is exclusive, so an interval that ends when another starts does not overlap it. It is used for
 * a job time, a Protection Window, blocked time and working hours, and it always lasts longer than zero.
 */
public record TimeInterval(Instant start, Instant end) {

    public TimeInterval {
        Objects.requireNonNull(start, "start");
        Objects.requireNonNull(end, "end");
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("An interval must end after it starts: " + start + " to " + end);
        }
    }

    public Duration duration() {
        return Duration.between(start, end);
    }

    public boolean overlaps(TimeInterval other) {
        return start.isBefore(other.end) && other.start.isBefore(end);
    }

    public boolean encloses(TimeInterval other) {
        return !other.start.isBefore(start) && !other.end.isAfter(end);
    }

    /** The same start, with the end moved later by {@code extra}, such as a job time plus its buffer. */
    public TimeInterval endingLaterBy(Duration extra) {
        return new TimeInterval(start, end.plus(extra));
    }
}
