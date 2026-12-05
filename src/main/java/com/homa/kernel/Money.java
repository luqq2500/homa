package com.homa.kernel;

/**
 * An amount of Malaysian ringgit, held in sen and never negative.
 *
 * <p>A money line is rounded once, to the nearest sen with halves rounded up ({@code PAID-5}). Every
 * calculation that can produce a fraction of a sen goes through {@link #times(long, long)}, so the rounding
 * happens in one place and only once per line.
 */
public record Money(long sen) implements Comparable<Money> {

    private static final long SEN_PER_RINGGIT = 100;

    public Money {
        if (sen < 0) {
            throw new IllegalArgumentException("Money cannot be negative: " + sen + " sen");
        }
    }

    public static Money ofSen(long sen) {
        return new Money(sen);
    }

    public static Money ofRinggit(long ringgit) {
        return new Money(Math.multiplyExact(ringgit, SEN_PER_RINGGIT));
    }

    public Money plus(Money other) {
        return new Money(Math.addExact(sen, other.sen));
    }

    public Money minus(Money other) {
        if (other.sen > sen) {
            throw new IllegalArgumentException("Cannot take " + other + " from " + this);
        }
        return new Money(sen - other.sen);
    }

    /**
     * This amount times {@code numerator / denominator}, rounded once to the nearest sen, halves up.
     *
     * <p>A ratio keeps the arithmetic exact: 15.5% is {@code times(155, 1000)}, and 1 hour 15 minutes of a
     * rate is {@code times(75, 60)}.
     */
    public Money times(long numerator, long denominator) {
        if (numerator < 0) {
            throw new IllegalArgumentException("The numerator cannot be negative: " + numerator);
        }
        if (denominator <= 0) {
            throw new IllegalArgumentException("The denominator must be positive: " + denominator);
        }
        long scaled = Math.multiplyExact(sen, numerator);
        long roundedUp = Math.addExact(Math.multiplyExact(scaled, 2), denominator);
        return new Money(roundedUp / Math.multiplyExact(denominator, 2));
    }

    @Override
    public int compareTo(Money other) {
        return Long.compare(sen, other.sen);
    }

    @Override
    public String toString() {
        return "RM%d.%02d".formatted(sen / SEN_PER_RINGGIT, sen % SEN_PER_RINGGIT);
    }
}
