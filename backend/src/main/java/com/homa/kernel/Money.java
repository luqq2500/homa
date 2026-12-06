package com.homa.kernel;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Ringgit held as whole sen. */
public record Money(long sen) {

    private static final BigDecimal SEN_PER_RINGGIT = BigDecimal.valueOf(100);

    /** One money line, rounded once to the nearest sen, half up (RES-26). */
    public static Money ofRinggit(BigDecimal ringgit) {
        return new Money(ringgit.multiply(SEN_PER_RINGGIT).setScale(0, RoundingMode.HALF_UP).longValueExact());
    }
}
