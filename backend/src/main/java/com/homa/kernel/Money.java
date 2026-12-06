package com.homa.kernel;

import java.math.BigDecimal;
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
}
