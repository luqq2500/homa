package com.homa.payment.domain;

import com.homa.kernel.Money;

/**
 * A share of an amount, in basis points: 15.5% is 1,550. The share of an amount is worked out once, to the nearest sen,
 * halves up (PAID-5).
 */
public record Percentage(int basisPoints) {

    private static final int WHOLE = 10_000;

    public Percentage {
        if (basisPoints < 0 || basisPoints > WHOLE) {
            throw new IllegalArgumentException("A percentage is from 0% to 100%");
        }
    }

    /** This share of {@code amount}, rounded once. */
    public Money of(Money amount) {
        return amount.times(basisPoints, WHOLE);
    }
}
