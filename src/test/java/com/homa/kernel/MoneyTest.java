package com.homa.kernel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class MoneyTest {

    @Test
    void ringgitAreHeldAsSen() {
        assertThat(Money.ofRinggit(25).sen()).isEqualTo(2_500);
    }

    @Test
    void moneyIsEqualByValue() {
        assertThat(Money.ofRinggit(220)).isEqualTo(Money.ofSen(22_000)).hasSameHashCodeAs(Money.ofSen(22_000));
        assertThat(Money.ofRinggit(220)).isNotEqualTo(Money.ofSen(22_001));
    }

    @Test
    void noMoneyIsAllowedButLessThanNoneIsNot() {
        assertThat(Money.ofSen(0).sen()).isZero();
        assertThatThrownBy(() -> Money.ofSen(-1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Money cannot be negative: -1 sen");
    }

    @Test
    void ringgitTooLargeToHoldAreRefused() {
        assertThatThrownBy(() -> Money.ofRinggit(Long.MAX_VALUE)).isInstanceOf(ArithmeticException.class);
    }

    @Test
    void addingMoneyAddsTheSen() {
        assertThat(Money.ofRinggit(200).plus(Money.ofRinggit(20))).isEqualTo(Money.ofRinggit(220));
    }

    @Test
    void addingMoneyPastTheLimitIsRefused() {
        assertThatThrownBy(() -> Money.ofSen(Long.MAX_VALUE).plus(Money.ofSen(1)))
                .isInstanceOf(ArithmeticException.class);
    }

    @Test
    void subtractingMoneyLeavesTheDifference() {
        assertThat(Money.ofRinggit(220).minus(Money.ofSen(3_410))).isEqualTo(Money.ofSen(18_590));
    }

    @Test
    void subtractingAllOfTheMoneyLeavesNone() {
        assertThat(Money.ofRinggit(50).minus(Money.ofRinggit(50))).isEqualTo(Money.ofSen(0));
    }

    @Test
    void moneyCannotBeNegative() {
        assertThatThrownBy(() -> Money.ofRinggit(50).minus(Money.ofSen(5_001)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Cannot take RM50.01 from RM50.00");
        assertThatThrownBy(() -> Money.ofRinggit(220).minus(Money.ofRinggit(230)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void multiplyingByAWholeRatioIsExact() {
        assertThat(Money.ofRinggit(25).times(8, 1)).isEqualTo(Money.ofRinggit(200));
        assertThat(Money.ofRinggit(200).times(1, 4)).isEqualTo(Money.ofRinggit(50));
    }

    @Test
    void multiplyingByZeroLeavesNoMoney() {
        assertThat(Money.ofRinggit(25).times(0, 1)).isEqualTo(Money.ofSen(0));
    }

    @Test
    @Tag("PAID-5")
    void aJobOfOneHourFifteenMinutesAtRm25AnHourWithTheTravelFeeIsRm51Point25() {
        Money hoursFee = Money.ofRinggit(25).times(75, 60);

        assertThat(hoursFee).isEqualTo(Money.ofSen(3_125));
        assertThat(hoursFee.plus(Money.ofRinggit(20))).isEqualTo(Money.ofSen(5_125));
    }

    @Test
    @Tag("PAID-5")
    void moneyRoundsHalfUpToTheSen() {
        Money fee = Money.ofSen(5_125).times(155, 1_000);

        assertThat(fee).isEqualTo(Money.ofSen(794));
        assertThat(fee).hasToString("RM7.94");
        assertThat(Money.ofSen(1).times(1, 2)).hasToString("RM0.01");
    }

    @Test
    @Tag("PAID-5")
    void exactlyHalfASenRoundsUp() {
        assertThat(Money.ofSen(1).times(1, 2)).isEqualTo(Money.ofSen(1));
        assertThat(Money.ofSen(3).times(1, 2)).isEqualTo(Money.ofSen(2));
        assertThat(Money.ofSen(5).times(1, 2)).isEqualTo(Money.ofSen(3));
    }

    @Test
    @Tag("PAID-5")
    void justUnderHalfASenRoundsDownAndJustOverRoundsUp() {
        assertThat(Money.ofSen(499).times(1, 1_000)).isEqualTo(Money.ofSen(0));
        assertThat(Money.ofSen(501).times(1, 1_000)).isEqualTo(Money.ofSen(1));
    }

    @Test
    @Tag("PAID-5")
    void aLineIsRoundedOnceOnTheWholeRatioBecauseRoundingInStepsDrifts() {
        // A quarter of 5 sen is 1.25, which rounds to 1 sen. Half of 5 sen rounds to 3 sen first, and half of
        // that is 1.5, which rounds to 2 sen: rounding twice is a sen out.
        assertThat(Money.ofSen(5).times(1, 4)).isEqualTo(Money.ofSen(1));
        assertThat(Money.ofSen(5).times(1, 2).times(1, 2)).isEqualTo(Money.ofSen(2));
    }

    @Test
    void aNegativeRatioIsRefused() {
        assertThatThrownBy(() -> Money.ofSen(100).times(-1, 2)).isInstanceOf(IllegalArgumentException.class);
        // No money times a negative ratio would still come out as no money, so only the ratio check refuses it.
        assertThatThrownBy(() -> Money.ofSen(0).times(-1, 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("The numerator cannot be negative: -1");
    }

    @Test
    void aRatioWithoutAPositiveDenominatorIsRefused() {
        assertThatThrownBy(() -> Money.ofSen(100).times(1, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Money.ofSen(100).times(1, -1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aProductTooLargeToHoldIsRefusedAtEachStep() {
        long half = Long.MAX_VALUE / 2;
        assertThatThrownBy(() -> Money.ofSen(Long.MAX_VALUE).times(2, 1)).isInstanceOf(ArithmeticException.class);
        assertThatThrownBy(() -> Money.ofSen(half + 1).times(1, 1)).isInstanceOf(ArithmeticException.class);
        assertThatThrownBy(() -> Money.ofSen(half).times(1, 5)).isInstanceOf(ArithmeticException.class);
        assertThatThrownBy(() -> Money.ofSen(0).times(1, half + 1)).isInstanceOf(ArithmeticException.class);
    }

    @Test
    void moneyIsOrderedByItsAmount() {
        assertThat(Money.ofSen(1)).isLessThan(Money.ofSen(2));
        assertThat(Money.ofSen(2)).isGreaterThan(Money.ofSen(1));
        assertThat(Money.ofSen(2)).isEqualByComparingTo(Money.ofSen(2));
    }

    @Test
    void moneyIsShownAsRinggitAndSen() {
        assertThat(Money.ofSen(0)).hasToString("RM0.00");
        assertThat(Money.ofSen(5)).hasToString("RM0.05");
        assertThat(Money.ofSen(18_590)).hasToString("RM185.90");
        assertThat(Money.ofRinggit(220)).hasToString("RM220.00");
        assertThat(Money.ofSen(1_234_567)).hasToString("RM12345.67");
    }
}
