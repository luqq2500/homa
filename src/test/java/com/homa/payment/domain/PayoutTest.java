package com.homa.payment.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.kernel.Money;
import com.homa.payment.domain.exception.PaymentRuleViolation;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Kemas Home is owed for Aisyah's Saturday job. Its Protection Window ends on Sunday at 14:00. */
class PayoutTest {

    private static final Instant SUNDAY_14_00 = Instant.parse("2026-12-13T06:00:00Z");
    private static final ReservationId RESERVATION = new ReservationId("reservation-1");
    private static final ProviderId KEMAS_HOME = new ProviderId("kemas-home");
    private static final Instant AS_OF = Instant.parse("2026-12-05T02:00:00Z");
    private static final PayoutAccount VERIFIED = new PayoutAccount(KEMAS_HOME, "acct_maybank", true, AS_OF);
    private static final PayoutAccount PENDING = new PayoutAccount(KEMAS_HOME, "acct_new", false, AS_OF);

    private static Payout owedFor(Money earning) {
        return Payout.waitingFor(RESERVATION, KEMAS_HOME, earning, SUNDAY_14_00);
    }

    private static Payout aisyahsJob() {
        return owedFor(Money.ofRinggit(220));
    }

    // The platform fee

    @Test
    @Tag("PAID-3")
    void platformFeeOnTwoHundredTwentyIsThirtyFourTen() {
        Payout payout = aisyahsJob();

        assertThat(payout.fee()).isEqualTo(Money.ofSen(3_410));
        assertThat(payout.net()).isEqualTo(Money.ofSen(18_590));
        assertThat(payout.earning()).isEqualTo(Money.ofRinggit(220));
    }

    @Test
    @Tag("PAID-3")
    @Tag("REPORT-8")
    void customerNoShowFeePaysFiftyNineFifteen() {
        Payout payout = owedFor(Money.ofRinggit(70));

        assertThat(payout.fee()).isEqualTo(Money.ofSen(1_085));
        assertThat(payout.net()).isEqualTo(Money.ofSen(5_915));
    }

    @Test
    @Tag("PAID-5")
    void netPlusFeeAlwaysEqualsGross() {
        Payout payout = owedFor(Money.ofSen(5_125));

        assertThat(payout.fee()).isEqualTo(Money.ofSen(794));
        assertThat(payout.net()).isEqualTo(Money.ofSen(4_331));
        assertThat(payout.fee().plus(payout.net())).isEqualTo(payout.earning());
    }

    @Test
    @Tag("PAID-2")
    @Tag("HANDLE-4")
    void payoutWaitsUntilTheJobIsCompleted() {
        Instant mondayNoon = SUNDAY_14_00.plus(Duration.ofHours(22));

        Payout markedCompletedOnMonday = aisyahsJob();

        assertThat(markedCompletedOnMonday.amountToSend(mondayNoon, VERIFIED)).contains(Money.ofSen(18_590));
    }

    @Test
    @Tag("PAID-3")
    @Tag("PAID-4")
    void feePayoutOfFiftyPaysFortyTwoTwentyFive() {
        Payout payout = owedFor(Money.ofRinggit(50));

        assertThat(payout.fee()).isEqualTo(Money.ofSen(775));
        assertThat(payout.net()).isEqualTo(Money.ofSen(4_225));
    }

    @Test
    @Tag("PAID-3")
    void theFeeIsFifteenAndAHalfPercentOfEveryPayout() {
        assertThat(Payout.PLATFORM_FEE).isEqualTo(new Percentage(1_550));
        assertThat(aisyahsJob().platformFee()).isEqualTo(Payout.PLATFORM_FEE);
    }

    @Test
    @Tag("PAID-3")
    void payoutUsesTheFeeInForceAtCheckout() {
        Payout older = Payout.restore(
                RESERVATION, KEMAS_HOME, Money.ofRinggit(220), new Percentage(1_000), SUNDAY_14_00, 0, PayoutStatus.WAITING, 3);

        assertThat(older.platformFee()).isEqualTo(new Percentage(1_000));
        assertThat(older.fee()).isEqualTo(Money.ofRinggit(22));
        assertThat(older.net()).isEqualTo(Money.ofRinggit(198));
        assertThat(older.version()).isEqualTo(3);
    }

    @Test
    @Tag("PAID-5")
    void platformFeeRoundsHalfUpOncePerLine() {
        // 1 hour 15 minutes of one helper at RM25, and RM20 for travel: RM51.25, and a fee of 7.94375.
        Payout payout = owedFor(Money.ofSen(5_125));

        assertThat(payout.fee()).isEqualTo(Money.ofSen(794));
        assertThat(payout.net()).isEqualTo(Money.ofSen(4_331));
        assertThat(payout.fee().plus(payout.net())).isEqualTo(payout.earning());
    }

    @Test
    @Tag("PAID-5")
    void aFeeOfExactlyHalfASenRoundsUp() {
        // RM1.00 is 15.5 sen of fee.
        Payout payout = owedFor(Money.ofRinggit(1));

        assertThat(payout.fee()).isEqualTo(Money.ofSen(16));
        assertThat(payout.net()).isEqualTo(Money.ofSen(84));
    }

    // When it is paid

    @Test
    @Tag("PAID-2")
    void payoutIsReleasableFromTheWindowEndWithNoReport() {
        Payout payout = aisyahsJob();

        assertThat(payout.amountToSend(SUNDAY_14_00.minusSeconds(1), VERIFIED)).isEmpty();
        assertThat(payout.amountToSend(SUNDAY_14_00, VERIFIED)).contains(Money.ofSen(18_590));
        assertThat(payout.amountToSend(SUNDAY_14_00.plusSeconds(1), VERIFIED)).contains(Money.ofSen(18_590));
    }

    @Test
    @Tag("PAID-2")
    void aPayoutIsOnlyToBeSentWhileItWaits() {
        assertThat(aisyahsJob().status()).isEqualTo(PayoutStatus.WAITING);
        assertThat(aisyahsJob().openReports()).isZero();
        assertThat(aisyahsJob().protectionWindowEnd()).isEqualTo(SUNDAY_14_00);
        assertThat(aisyahsJob().reservationId()).isEqualTo(RESERVATION);
        assertThat(aisyahsJob().providerId()).isEqualTo(KEMAS_HOME);
        assertThat(aisyahsJob().version()).isZero();
    }

    @Test
    @Tag("PAID-2")
    void aReportThatIsStillOpenHoldsThePayoutBack() {
        Payout payout = aisyahsJob();

        payout.reportOpened();

        assertThat(payout.openReports()).isEqualTo(1);
        assertThat(payout.amountToSend(SUNDAY_14_00.plusSeconds(3_600), VERIFIED)).isEmpty();
    }

    @Test
    @Tag("PAID-2")
    void payoutWaitsUntilEveryReportIsResolved() {
        Payout payout = aisyahsJob();
        payout.reportOpened();
        payout.reportOpened();

        payout.reportResolved();
        assertThat(payout.amountToSend(SUNDAY_14_00, VERIFIED)).isEmpty();
        payout.reportResolved();

        assertThat(payout.openReports()).isZero();
        assertThat(payout.amountToSend(SUNDAY_14_00, VERIFIED)).contains(Money.ofSen(18_590));
    }

    @Test
    @Tag("PAID-2")
    void aReportCannotBeResolvedWhenNoneIsOpen() {
        Payout payout = aisyahsJob();

        assertThatThrownBy(payout::reportResolved)
                .isInstanceOf(PaymentRuleViolation.class)
                .hasMessage("No report is open for this payout");
        assertThat(payout.openReports()).isZero();
    }

    @Test
    @Tag("PAID-4")
    void cancellationFeeIsReleasableWhenTheProtectionWindowEnds() {
        Payout fee = owedFor(Money.ofRinggit(50));

        assertThat(fee.amountToSend(SUNDAY_14_00.minusSeconds(1), VERIFIED)).isEmpty();
        assertThat(fee.amountToSend(SUNDAY_14_00, VERIFIED)).contains(Money.ofSen(4_225));
        fee.reportOpened();
        assertThat(fee.amountToSend(SUNDAY_14_00, VERIFIED)).isEmpty();
    }

    @Test
    @Tag("SETUP-7")
    void payoutWaitsWhileThePayoutAccountIsUnverified() {
        Payout payout = aisyahsJob();

        assertThat(payout.amountToSend(SUNDAY_14_00, PENDING)).isEmpty();
        assertThat(payout.amountToSend(SUNDAY_14_00, VERIFIED)).isPresent();
    }

    @Test
    @Tag("SETUP-7")
    void nothingIsSentToAnotherProvidersAccount() {
        Payout payout = aisyahsJob();
        PayoutAccount rinas = new PayoutAccount(new ProviderId("rina-cleaning"), "acct_rina", true, AS_OF);

        assertThatThrownBy(() -> payout.amountToSend(SUNDAY_14_00, rinas))
                .isInstanceOf(PaymentRuleViolation.class)
                .hasMessage("That payout account is not this provider's");
    }

    // Sending it

    @Test
    @Tag("PAID-2")
    void aPayoutThatWasSentIsReleasedAndIsNotSentAgain() {
        Payout payout = aisyahsJob();

        payout.sent();

        assertThat(payout.status()).isEqualTo(PayoutStatus.RELEASED);
        assertThat(payout.amountToSend(SUNDAY_14_00, VERIFIED)).isEmpty();
        assertThatThrownBy(payout::sent)
                .isInstanceOf(PaymentRuleViolation.class)
                .hasMessage("Only a payout that waits to be sent can be sent. This one is Released");
    }

    @Test
    @Tag("REPORT-7")
    void aPayoutIsCancelledWhenItsCompletedReservationIsCancelled() {
        Payout payout = aisyahsJob();

        payout.cancel();

        assertThat(payout.status()).isEqualTo(PayoutStatus.CANCELLED);
        assertThat(payout.amountToSend(SUNDAY_14_00, VERIFIED)).isEmpty();
        assertThatThrownBy(payout::sent).isInstanceOf(PaymentRuleViolation.class);
    }

    @Test
    @Tag("REPORT-7")
    void aPayoutThatWasSentCannotBeCancelled() {
        Payout payout = aisyahsJob();
        payout.sent();

        assertThatThrownBy(payout::cancel)
                .isInstanceOf(PaymentRuleViolation.class)
                .hasMessage("A payout that was sent cannot be cancelled");
        assertThat(payout.status()).isEqualTo(PayoutStatus.RELEASED);
    }

    @Test
    @Tag("PAID-6")
    void failedTransferIsRetriedOnce() {
        Payout payout = aisyahsJob();

        payout.transferFailed();

        assertThat(payout.status()).isEqualTo(PayoutStatus.RETRYING);
        assertThat(payout.amountToSend(SUNDAY_14_00, VERIFIED)).contains(Money.ofSen(18_590));
    }

    @Test
    @Tag("PAID-6")
    void theRetryThatGoesThroughReleasesThePayout() {
        Payout payout = aisyahsJob();
        payout.transferFailed();

        payout.sent();

        assertThat(payout.status()).isEqualTo(PayoutStatus.RELEASED);
    }

    @Test
    @Tag("PAID-6")
    void secondTransferFailureGoesToSupport() {
        Payout payout = aisyahsJob();
        payout.transferFailed();

        payout.transferFailed();

        assertThat(payout.status()).isEqualTo(PayoutStatus.NEEDS_SUPPORT);
        assertThat(payout.amountToSend(SUNDAY_14_00, VERIFIED)).isEmpty();
    }

    @Test
    @Tag("PAID-6")
    void aPayoutWithSupportIsNotSentOrFailedAgain() {
        Payout payout = aisyahsJob();
        payout.transferFailed();
        payout.transferFailed();

        assertThatThrownBy(payout::sent)
                .isInstanceOf(PaymentRuleViolation.class)
                .hasMessage("Only a payout that waits to be sent can be sent. This one is Needs Support");
        assertThatThrownBy(payout::transferFailed).isInstanceOf(PaymentRuleViolation.class);
        assertThat(payout.status()).isEqualTo(PayoutStatus.NEEDS_SUPPORT);
    }

    @Test
    @Tag("PAID-6")
    void aReleasedPayoutCannotFail() {
        Payout payout = aisyahsJob();
        payout.sent();

        assertThatThrownBy(payout::transferFailed)
                .isInstanceOf(PaymentRuleViolation.class)
                .hasMessage("Only a payout that waits to be sent can be sent. This one is Released");
        assertThat(payout.status()).isEqualTo(PayoutStatus.RELEASED);
    }

    // What a payout needs

    @Test
    @Tag("PAID-3")
    void aPayoutIsForMoreThanNothing() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> owedFor(Money.ofSen(0)))
                .withMessage("A payout is for more than nothing");
    }

    @Test
    @Tag("PAID-2")
    void aPayoutCannotHaveFewerThanNoOpenReports() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> Payout.restore(
                        RESERVATION, KEMAS_HOME, Money.ofRinggit(220), Payout.PLATFORM_FEE, SUNDAY_14_00, -1, PayoutStatus.WAITING, 1))
                .withMessage("A payout cannot have fewer than no open reports");
        assertThat(Payout.restore(
                                RESERVATION, KEMAS_HOME, Money.ofRinggit(220), Payout.PLATFORM_FEE, SUNDAY_14_00, 0, PayoutStatus.WAITING, 1)
                        .openReports())
                .isZero();
    }

    @Test
    @Tag("PAID-2")
    void aPayoutNeedsEveryPartOfItsDescription() {
        Money earning = Money.ofRinggit(220);
        Percentage fee = Payout.PLATFORM_FEE;

        assertThatNullPointerException()
                .isThrownBy(() -> Payout.restore(null, KEMAS_HOME, earning, fee, SUNDAY_14_00, 0, PayoutStatus.WAITING, 1))
                .withMessage("reservationId");
        assertThatNullPointerException()
                .isThrownBy(() -> Payout.restore(RESERVATION, null, earning, fee, SUNDAY_14_00, 0, PayoutStatus.WAITING, 1))
                .withMessage("providerId");
        assertThatNullPointerException()
                .isThrownBy(() -> Payout.restore(RESERVATION, KEMAS_HOME, null, fee, SUNDAY_14_00, 0, PayoutStatus.WAITING, 1))
                .withMessage("earning");
        assertThatNullPointerException()
                .isThrownBy(() -> Payout.restore(RESERVATION, KEMAS_HOME, earning, null, SUNDAY_14_00, 0, PayoutStatus.WAITING, 1))
                .withMessage("platformFee");
        assertThatNullPointerException()
                .isThrownBy(() -> Payout.restore(RESERVATION, KEMAS_HOME, earning, fee, null, 0, PayoutStatus.WAITING, 1))
                .withMessage("protectionWindowEnd");
        assertThatNullPointerException()
                .isThrownBy(() -> Payout.restore(RESERVATION, KEMAS_HOME, earning, fee, SUNDAY_14_00, 0, null, 1))
                .withMessage("status");
    }
}
