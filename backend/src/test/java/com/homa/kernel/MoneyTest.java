package com.homa.kernel;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class MoneyTest {

    @Test
    @Tag("RES-26")
    void moneyRoundsEachLineOnceToNearestSenHalfUp() {
        // A 1h 15m, 1-helper job totals RM51.25; its 15.5% platform fee is 7.94375 and becomes RM7.94.
        Money fee = Money.ofRinggit(new BigDecimal("7.94375"));

        assertThat(fee).isEqualTo(Money.ofSen(794));
    }

    @Test
    @Tag("RES-26")
    void moneyRoundsHalfSenUp() {
        assertThat(Money.ofRinggit(new BigDecimal("0.005"))).isEqualTo(Money.ofSen(1));
    }

    @Test
    @Tag("RES-26")
    void moneyKeepsWholeSenAsTheyAre() {
        assertThat(Money.ofRinggit(new BigDecimal("185.90"))).isEqualTo(Money.ofSen(18590));
        assertThat(Money.ofRinggit(new BigDecimal("25"))).isEqualTo(Money.ofSen(2500));
    }

    @Test
    @Tag("RES-26")
    void moneyHoldsItsAmountInSen() {
        assertThat(Money.ofRinggit(new BigDecimal("34.10")).sen()).isEqualTo(3410);
    }
}
