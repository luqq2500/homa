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

    @Test
    void moneyAddsAndSubtractsWholeSen() {
        assertThat(Money.ofSen(20000).plus(Money.ofSen(2000))).isEqualTo(Money.ofSen(22000));
        assertThat(Money.ofSen(22000).minus(Money.ofSen(5000))).isEqualTo(Money.ofSen(17000));
        assertThat(Money.ofSen(0).isZero()).isTrue();
        assertThat(Money.ofSen(1).isZero()).isFalse();
    }

    @Test
    @Tag("RES-6")
    void aHoursFeeIsRateTimesHoursTimesHelpers() {
        // 25 x 4 hours x 2 helpers = RM200; a 1h 15m, 1-helper job is 25 x 1.25 = RM31.25.
        assertThat(Money.ofSen(2500).multipliedBy(4 * 60 * 2, 60)).isEqualTo(Money.ofSen(20000));
        assertThat(Money.ofSen(2500).multipliedBy(75, 60)).isEqualTo(Money.ofSen(3125));
    }

    @Test
    @Tag("RES-24")
    @Tag("RES-26")
    void aPercentageIsRoundedOnceToTheNearestSenHalfUp() {
        // The 15.5% platform fee: RM34.10 on RM220, RM7.94 on RM51.25 (7.94375), RM7.75 on RM50.
        assertThat(Money.ofSen(22000).multipliedBy(1550, 10000)).isEqualTo(Money.ofSen(3410));
        assertThat(Money.ofSen(5125).multipliedBy(1550, 10000)).isEqualTo(Money.ofSen(794));
        assertThat(Money.ofSen(5000).multipliedBy(1550, 10000)).isEqualTo(Money.ofSen(775));
        // Exactly half a sen goes up: 1 sen x 1/2.
        assertThat(Money.ofSen(1).multipliedBy(1, 2)).isEqualTo(Money.ofSen(1));
        assertThat(Money.ofSen(1).multipliedBy(499, 1000)).isEqualTo(Money.ofSen(0));
    }
}
