package com.homa.kernel;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class MoneyTest {

    @Test
    @Tag("RES-26")
    void moneyRoundsEachLineOnceToNearestSenHalfUp() {
        // A 1h 15m, 1-helper job: platform fee of 51.25 x 15.5% = 7.94375 is RM7.94.
        Money platformFee = Money.ofRinggit(new BigDecimal("7.94375"));

        assertThat(platformFee).isEqualTo(new Money(794));
    }

    @Test
    @Tag("RES-26")
    void moneyRoundsHalfSenUp() {
        assertThat(Money.ofRinggit(new BigDecimal("0.005"))).isEqualTo(new Money(1));
    }

    @Test
    @Tag("RES-26")
    void moneyRoundsBelowHalfSenDown() {
        assertThat(Money.ofRinggit(new BigDecimal("0.004"))).isEqualTo(new Money(0));
    }

    @Test
    @Tag("RES-26")
    void moneyKeepsWholeSenAsTheyAre() {
        // The standard reservation: 25 x 4 x 2 + 20 = RM220.
        assertThat(Money.ofRinggit(new BigDecimal("220"))).isEqualTo(new Money(22_000));
    }
}
