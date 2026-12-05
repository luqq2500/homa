package com.homa.payment.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import com.homa.kernel.Money;
import java.time.Instant;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class PayoutValuesTest {

    private static final Instant AS_OF = Instant.parse("2026-12-05T02:00:00Z");

    @Test
    @Tag("PAID-5")
    void aPercentageOfAnAmountIsRoundedOnceToTheNearestSenHalvesUp() {
        assertThat(new Percentage(1_550).of(Money.ofRinggit(220))).isEqualTo(Money.ofSen(3_410));
        assertThat(new Percentage(1_550).of(Money.ofSen(5_125))).isEqualTo(Money.ofSen(794));
        assertThat(new Percentage(5_000).of(Money.ofSen(1))).isEqualTo(Money.ofSen(1));
        assertThat(new Percentage(4_999).of(Money.ofSen(1))).isEqualTo(Money.ofSen(0));
        assertThat(new Percentage(10_000).of(Money.ofRinggit(50))).isEqualTo(Money.ofRinggit(50));
        assertThat(new Percentage(0).of(Money.ofRinggit(50))).isEqualTo(Money.ofSen(0));
    }

    @Test
    @Tag("PAID-3")
    void aPercentageIsFromNothingToAll() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new Percentage(-1))
                .withMessage("A percentage is from 0% to 100%");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new Percentage(10_001))
                .withMessage("A percentage is from 0% to 100%");
        assertThat(new Percentage(1_550).basisPoints()).isEqualTo(1_550);
    }

    @Test
    @Tag("PAID-2")
    void aReservationAndAProviderNeedAnId() {
        assertThat(new ReservationId("reservation-1").value()).isEqualTo("reservation-1");
        assertThat(new ProviderId("kemas-home").value()).isEqualTo("kemas-home");
        for (String missing : new String[] {null, "", "  "}) {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> new ReservationId(missing))
                    .withMessage("The reservation ID is required");
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> new ProviderId(missing))
                    .withMessage("The provider ID is required");
        }
    }

    @Test
    @Tag("SETUP-7")
    void aPayoutAccountNeedsAProviderAReferenceAndATime() {
        ProviderId provider = new ProviderId("kemas-home");

        PayoutAccount account = new PayoutAccount(provider, "acct_maybank", true, AS_OF);

        assertThat(account.providerId()).isEqualTo(provider);
        assertThat(account.reference()).isEqualTo("acct_maybank");
        assertThat(account.verified()).isTrue();
        assertThat(account.asOf()).isEqualTo(AS_OF);
        for (String missing : new String[] {null, "", "  "}) {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> new PayoutAccount(provider, missing, true, AS_OF))
                    .withMessage("The payout account reference is required");
        }
        assertThatNullPointerException()
                .isThrownBy(() -> new PayoutAccount(null, "acct_maybank", true, AS_OF))
                .withMessage("providerId");
        assertThatNullPointerException()
                .isThrownBy(() -> new PayoutAccount(provider, "acct_maybank", true, null))
                .withMessage("asOf");
    }

    @Test
    @Tag("PAID-6")
    void everyPayoutStatusHasAWordForIt() {
        assertThat(PayoutStatus.WAITING.label()).isEqualTo("Waiting");
        assertThat(PayoutStatus.RELEASED.label()).isEqualTo("Released");
        assertThat(PayoutStatus.RETRYING.label()).isEqualTo("Retrying");
        assertThat(PayoutStatus.NEEDS_SUPPORT.label()).isEqualTo("Needs Support");
    }
}
