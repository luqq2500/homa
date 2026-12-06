package com.homa.payment.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.kernel.Money;
import com.homa.payment.domain.Payout.Kind;
import com.homa.payment.domain.Payout.Status;
import com.homa.payment.domain.Payout.WaitReason;
import com.homa.payment.domain.exception.RuleViolation;
import java.lang.reflect.RecordComponent;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class PaymentDomainTest {

    private static final Money TOTAL = Money.ofSen(22000);

    /** A moment in December 2026, Malaysian time. */
    private static Instant at(int day, int hour, int minute) {
        return LocalDateTime.of(2026, 12, day, hour, minute).atZone(com.homa.kernel.MalaysiaTime.ZONE).toInstant();
    }

    private static Payment due() {
        return Payment.due("res-1", "aisyah", "kemas-home", TOTAL, 1550);
    }

    private static void assertRefused(String rule, Runnable action) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(RuleViolation.class, e -> assertThat(e.rule()).isEqualTo(rule));
    }

    // ---- Payment (RES-7, RES-11) ----------------------------------------------------------------------------------

    @Test
    @Tag("RES-7")
    void heldFromConfirmation() {
        // Aisyah pays RM220 by FPX on Monday 20:00: Homa holds the RM220.
        assertThat(due().isHeld()).isFalse();
        assertThat(due().heldCharge()).isEmpty();

        Payment.Confirmation confirmation = due().confirm("fpx-1", TOTAL, at(7, 20, 0));

        assertThat(confirmation.counted()).isTrue();
        assertThat(confirmation.payment().isHeld()).isTrue();
        assertThat(confirmation.payment().heldCharge()).hasValueSatisfying(c -> {
            assertThat(c.chargeId()).isEqualTo("fpx-1");
            assertThat(c.amount()).isEqualTo(TOTAL);
            assertThat(c.confirmedAt()).isEqualTo(at(7, 20, 0));
        });
        assertThat(confirmation.payment().total()).isEqualTo(TOTAL);
        assertThat(confirmation.payment().platformFeeBasisPoints()).isEqualTo(1550);
        assertThat(confirmation.payment().customerId()).isEqualTo("aisyah");
        assertThat(confirmation.payment().providerId()).isEqualTo("kemas-home");
    }

    @Test
    @Tag("RES-11")
    void firstConfirmedPaymentCountsAndSecondIsRefundedInFull() {
        // Aisyah's card retry confirms at 20:04 and her bank payment at 20:06: the 20:06 payment is refunded.
        Payment first = due().confirm("card-retry", TOTAL, at(7, 20, 4)).payment();

        Payment.Confirmation second = first.confirm("fpx-1", TOTAL, at(7, 20, 6));

        assertThat(second.counted()).isFalse();
        assertThat(second.payment().heldCharge()).hasValueSatisfying(c -> assertThat(c.chargeId()).isEqualTo("card-retry"));
        assertThat(second.payment().charges()).extracting(Payment.Charge::counts).containsExactly(true, false);
        assertThat(second.payment().charges()).hasSize(2);
    }

    // ---- Refund (CNL-7, CNL-9) ----------------------------------------------------------------------------------------

    @Test
    @Tag("CNL-7")
    void isSentAtOnceWhenDecided() {
        Refund decided = Refund.decide("refund-1", "res-1", "fpx-1", Money.ofSen(17000), Refund.Reason.RESERVATION_ENDED, at(11, 22, 0));

        assertThat(decided.status()).isEqualTo(Refund.Status.DECIDED);
        assertThat(decided.decidedAt()).isEqualTo(at(11, 22, 0));
        Refund sent = decided.sent(at(11, 22, 0));
        assertThat(sent.status()).isEqualTo(Refund.Status.SENT);
        assertThat(sent.settledAt()).isEqualTo(decided.decidedAt());
        assertThat(sent.amount()).isEqualTo(Money.ofSen(17000));
        assertThat(sent.chargeId()).isEqualTo("fpx-1");
        assertThat(sent.reason()).isEqualTo(Refund.Reason.RESERVATION_ENDED);
    }

    @Test
    @Tag("CNL-9")
    void failedRefundIsNotRetried() {
        // Aisyah's RM170 refund fails because her card has expired: Support sends it by hand, Homa never sends it again.
        Refund failed = Refund.decide("refund-1", "res-1", "fpx-1", Money.ofSen(17000), Refund.Reason.RESERVATION_ENDED, at(11, 22, 0)).failed(at(11, 22, 1));

        assertThat(failed.status()).isEqualTo(Refund.Status.FAILED);
        assertThat(failed.settledAt()).isEqualTo(at(11, 22, 1));
        assertRefused("CNL-9", () -> failed.sent(at(11, 22, 2)));
        assertRefused("CNL-9", () -> failed.failed(at(11, 22, 2)));
        Refund sent = Refund.decide("refund-2", "res-1", "fpx-1", TOTAL, Refund.Reason.PAYMENT_DID_NOT_COUNT, at(11, 22, 0)).sent(at(11, 22, 0));
        assertRefused("CNL-9", () -> sent.sent(at(11, 22, 1)));
        assertRefused("CNL-9", () -> sent.failed(at(11, 22, 1)));
    }

    // ---- Payout (RES-23 to RES-27, ERN-2) -------------------------------------------------------------------------------

    private static Payout reservationPayout() {
        return Payout.waiting("payout-1", "res-1", "kemas-home", Kind.RESERVATION, TOTAL, 1550, at(13, 14, 0));
    }

    @Test
    @Tag("RES-24")
    void platformFeeIs15Point5Percent() {
        // A RM220 payout pays Kemas Home RM185.90 after a RM34.10 fee.
        Payout payout = reservationPayout();

        assertThat(payout.gross()).isEqualTo(Money.ofSen(22000));
        assertThat(payout.fee()).isEqualTo(Money.ofSen(3410));
        assertThat(payout.net()).isEqualTo(Money.ofSen(18590));
        assertThat(payout.feeBasisPoints()).isEqualTo(1550);
    }

    @Test
    @Tag("RES-24")
    @Tag("RES-26")
    void aFeeIsRoundedOnceToTheNearestSen() {
        // A 1h 15m, 1-helper job totals RM51.25; its platform fee of 7.94375 is rounded to RM7.94.
        Payout payout = Payout.waiting("p", "r", "k", Kind.RESERVATION, Money.ofSen(5125), 1550, at(13, 14, 0));

        assertThat(payout.fee()).isEqualTo(Money.ofSen(794));
        assertThat(payout.net()).isEqualTo(Money.ofSen(4331));
    }

    @Test
    @Tag("RES-24")
    void feePayoutIsAlsoCharged() {
        // A RM50 cancellation fee pays Kemas Home RM42.25.
        Payout payout = Payout.waiting("payout-2", "res-1", "kemas-home", Kind.FEE, Money.ofSen(5000), 1550, at(13, 14, 0));

        assertThat(payout.fee()).isEqualTo(Money.ofSen(775));
        assertThat(payout.net()).isEqualTo(Money.ofSen(4225));
        assertThat(payout.kind()).isEqualTo(Kind.FEE);
    }

    @Test
    @Tag("RES-23")
    void releasedWhenCompletedWindowEndedAndReportsResolved() {
        // With no report, Kemas Home is paid at Sunday 14:00.
        Payout payout = reservationPayout();

        assertThat(payout.isDue(at(13, 13, 59), 0, true)).isFalse();
        assertThat(payout.isDue(at(13, 14, 0), 0, true)).isTrue();
        assertThat(payout.waitingFor(at(13, 14, 0), 0, true)).isEmpty();
        assertThat(payout.paid(at(13, 14, 0)).status()).isEqualTo(Status.PAID);
        assertThat(payout.paid(at(13, 14, 0)).paidAt()).isEqualTo(at(13, 14, 0));
    }

    @Test
    @Tag("RES-23")
    void waitsWhileAReportIsOpen() {
        // If Aisyah's report is still open then, the payout waits.
        Payout payout = reservationPayout();

        assertThat(payout.isDue(at(13, 14, 0), 1, true)).isFalse();
        assertThat(payout.waitingFor(at(13, 14, 0), 1, true)).contains(WaitReason.OPEN_REPORT);
        assertThat(payout.isDue(at(14, 9, 0), 0, true)).isTrue();
    }

    @Test
    @Tag("PRV-9")
    void waitsUntilNewPayoutAccountIsVerified() {
        // Kemas Home's Sunday payout is paid after the new account is verified on Monday.
        Payout payout = reservationPayout();

        assertThat(payout.waitingFor(at(13, 14, 0), 0, false)).contains(WaitReason.PAYOUT_ACCOUNT_NOT_VERIFIED);
        assertThat(payout.isDue(at(13, 14, 0), 0, false)).isFalse();
        assertThat(payout.isDue(at(14, 10, 0), 0, true)).isTrue();
    }

    @Test
    @Tag("ERN-2")
    void showsWaitingWithReasonOrPaidWithDate() {
        // On Saturday it shows "Waiting: Protection Window ends Sunday 14:00". After Sunday 14:00 it shows "Paid, Sunday".
        Payout payout = reservationPayout();

        assertThat(payout.waitingFor(at(12, 15, 0), 0, true)).contains(WaitReason.PROTECTION_WINDOW);
        assertThat(payout.releasableAt()).isEqualTo(at(13, 14, 0));
        assertThat(payout.waitingFor(at(12, 15, 0), 1, false)).as("the window is named first").contains(WaitReason.PROTECTION_WINDOW);
        assertThat(payout.waitingFor(at(13, 14, 0), 1, false)).as("then the report").contains(WaitReason.OPEN_REPORT);
        Payout paid = payout.paid(at(13, 14, 0));
        assertThat(paid.status()).isEqualTo(Status.PAID);
        assertThat(paid.paidAt()).isEqualTo(at(13, 14, 0));
        assertThat(paid.waitingFor(at(13, 15, 0), 0, true)).isEmpty();
        assertThat(paid.isDue(at(13, 15, 0), 0, true)).isFalse();
    }

    @Test
    @Tag("ERN-2")
    void aPayoutThatIsNoLongerWaitingWaitsForNothing() {
        Payout paid = reservationPayout().paid(at(13, 14, 0));

        assertThat(paid.waitingFor(at(12, 15, 0), 1, false)).isEmpty();
        assertThat(reservationPayout().transferFailed().waitingFor(at(12, 15, 0), 1, false)).isEmpty();
    }

    @Test
    @Tag("RES-25")
    void feePayoutFollowsReservationPayoutTiming() {
        // Aisyah's RM50 Friday cancellation fee pays Kemas Home at Sunday 14:00, when the Protection Window ends.
        Payout fee = Payout.waiting("payout-2", "res-1", "kemas-home", Kind.FEE, Money.ofSen(5000), 1550, at(13, 14, 0));

        assertThat(fee.waitingFor(at(11, 22, 0), 0, true)).contains(WaitReason.PROTECTION_WINDOW);
        assertThat(fee.isDue(at(13, 14, 0), 0, true)).isTrue();
        assertThat(fee.isDue(at(13, 14, 0), 1, true)).isFalse();
    }

    @Test
    @Tag("RES-27")
    void failedTransferIsRetriedOnceOnly() {
        // A payout to Kemas Home bounces, fails again on the retry, and Support contacts Azman.
        Payout bounced = reservationPayout().transferFailed();

        assertThat(bounced.status()).isEqualTo(Status.RETRY_PENDING);
        assertThat(bounced.transferAttempts()).isEqualTo(1);
        assertThat(bounced.isDue(at(14, 9, 0), 0, true)).as("the retry is the retrier's, not a second release").isFalse();

        Payout withSupport = bounced.transferFailed();
        assertThat(withSupport.status()).isEqualTo(Status.WITH_SUPPORT);
        assertThat(withSupport.transferAttempts()).isEqualTo(2);
        assertRefused("RES-27", withSupport::transferFailed);
        assertRefused("RES-23", () -> withSupport.paid(at(14, 9, 0)));

        Payout recovered = bounced.paid(at(14, 9, 0));
        assertThat(recovered.status()).isEqualTo(Status.PAID);
        assertThat(recovered.transferAttempts()).isEqualTo(2);
    }

    @Test
    @Tag("RPT-7")
    void aPayoutOfAReservationThatLaterEndsIsVoided() {
        Payout voided = reservationPayout().voided();

        assertThat(voided.status()).isEqualTo(Status.VOIDED);
        assertThat(voided.isDue(at(14, 9, 0), 0, true)).isFalse();
        assertRefused("RPT-7", voided::voided);
        assertRefused("RPT-7", () -> reservationPayout().paid(at(13, 14, 0)).voided());
        assertRefused("RES-23", () -> voided.paid(at(14, 9, 0)));
    }

    // ---- Ledger (ERN-3, Compliance list) ----------------------------------------------------------------------------------

    @Test
    @Tag("ERN-3")
    void totalsPaidForEachMonth() {
        // Ten reservations like Aisyah's in December show 10 x RM185.90 = RM1,859.00.
        Ledger ledger = Ledger.empty();
        for (int i = 0; i < 10; i++) {
            ledger = ledger.append(new LedgerEntry("e" + i, at(10 + i, 14, 0), LedgerEntry.Kind.PAYOUT_PAID, "res-" + i, "kemas-home", Money.ofSen(18590)));
        }
        ledger = ledger.append(new LedgerEntry("november", at(1, 0, 0).minusSeconds(60), LedgerEntry.Kind.PAYOUT_PAID, "res-n", "kemas-home", Money.ofSen(1)))
                .append(new LedgerEntry("other", at(20, 14, 0), LedgerEntry.Kind.PAYOUT_PAID, "res-o", "other-provider", Money.ofSen(7)))
                .append(new LedgerEntry("refund", at(20, 14, 0), LedgerEntry.Kind.REFUND_SENT, "res-r", "kemas-home", Money.ofSen(9)))
                .append(new LedgerEntry("held", at(20, 14, 0), LedgerEntry.Kind.PAYMENT_HELD, "res-h", "kemas-home", Money.ofSen(11)));

        assertThat(ledger.paidTo("kemas-home", YearMonth.of(2026, 12))).isEqualTo(Money.ofSen(185900));
        assertThat(ledger.paidTo("kemas-home", YearMonth.of(2026, 11))).isEqualTo(Money.ofSen(1));
        assertThat(ledger.paidTo("kemas-home", YearMonth.of(2027, 1))).isEqualTo(Money.ofSen(0));
        assertThat(ledger.paidTo("other-provider", YearMonth.of(2026, 12))).isEqualTo(Money.ofSen(7));
        assertThat(IntStream.range(0, 3).count()).isEqualTo(3);
    }

    @Test
    @Tag("ERN-3")
    void aMonthIsCountedInMalaysianTimeNotUtc() {
        // 17:00 UTC on 31 December is already 1 January in Malaysia.
        Ledger ledger = Ledger.empty().append(new LedgerEntry("e", Instant.parse("2026-12-31T17:00:00Z"), LedgerEntry.Kind.PAYOUT_PAID, "r", "k", Money.ofSen(100)));

        assertThat(ledger.paidTo("k", YearMonth.of(2027, 1))).isEqualTo(Money.ofSen(100));
        assertThat(ledger.paidTo("k", YearMonth.of(2026, 12))).isEqualTo(Money.ofSen(0));
    }

    @Test
    @Tag("Compliance list")
    void entriesHoldNoAddressOrIdentityNumber() {
        assertThat(Arrays.stream(LedgerEntry.class.getRecordComponents()).map(RecordComponent::getName))
                .containsExactly("id", "at", "kind", "reservationId", "providerId", "amount");
    }

    @Test
    @Tag("Compliance list")
    void aLedgerOnlyEverGrows() {
        Ledger one = Ledger.empty().append(new LedgerEntry("a", at(1, 0, 0), LedgerEntry.Kind.PAYMENT_HELD, "r", "k", Money.ofSen(1)));
        Ledger two = one.append(new LedgerEntry("b", at(2, 0, 0), LedgerEntry.Kind.PAYMENT_HELD, "r", "k", Money.ofSen(2)));

        assertThat(one.entries()).hasSize(1);
        assertThat(two.entries()).extracting(LedgerEntry::id).containsExactly("a", "b");
        assertThatThrownBy(() -> two.entries().remove(0)).isInstanceOf(UnsupportedOperationException.class);
    }
}
