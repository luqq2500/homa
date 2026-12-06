package com.homa.kernel;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;

/**
 * An amount of ringgit, held in sen. Each money line is rounded once to the nearest sen, half up (RES-26).
 */
public record Money(long sen) {

    public static Money ofSen(long sen) {
        return new Money(sen);
    }

    /** Rounds a ringgit amount once, to the nearest sen, half up. */
    public static Money ofRinggit(BigDecimal ringgit) {
        return new Money(ringgit.setScale(2, RoundingMode.HALF_UP).unscaledValue().longValueExact());
    }

    public Money plus(Money other) {
        return new Money(Math.addExact(sen, other.sen));
    }

    public Money minus(Money other) {
        return new Money(Math.subtractExact(sen, other.sen));
    }

    public boolean isZero() {
        return sen == 0;
    }

    /**
     * This amount times a fraction, rounded once to the nearest sen, half up (RES-26). Working in whole numbers keeps the
     * single rounding exact: 15.5% of RM51.25 is {@code multipliedBy(1550, 10000)} = 794.375 sen, which becomes 794.
     */
    public Money multipliedBy(long numerator, long denominator) {
        BigInteger product = BigInteger.valueOf(sen).multiply(BigInteger.valueOf(numerator));
        BigDecimal exact = new BigDecimal(product).divide(BigDecimal.valueOf(denominator), 10, RoundingMode.HALF_UP);
        return new Money(exact.setScale(0, RoundingMode.HALF_UP).longValueExact());
    }
}
