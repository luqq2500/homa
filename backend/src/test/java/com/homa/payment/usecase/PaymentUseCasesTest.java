package com.homa.payment.usecase;

import static com.homa.payment.usecase.PaymentWorld.at;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.ie.events.CheckoutRejectedIE;
import com.homa.ie.events.CheckoutStartedIE;
import com.homa.ie.events.PaymentConfirmedIE;
import com.homa.ie.events.PayoutAccountChangedIE;
import com.homa.ie.events.RefundFailedIE;
import com.homa.ie.events.ReportOpenedIE;
import com.homa.ie.events.ReportResolvedIE;
import com.homa.ie.events.ReservationCompletedIE;
import com.homa.ie.events.ReservationEndedIE;
import com.homa.ie.events.TransferFailedIE;
import com.homa.kernel.Money;
import com.homa.kernel.TimeInterval;
import com.homa.payment.domain.LedgerEntry;
import com.homa.payment.domain.Payout;
import com.homa.payment.domain.Refund;
import com.homa.payment.usecase.dto.EarningsRequest;
import com.homa.payment.usecase.dto.PaymentConfirmationRequest;
import com.homa.payment.usecase.dto.PaymentStartRequest;
import com.homa.payment.usecase.dto.PayoutReleaseRequest;
import com.homa.payment.usecase.dto.TransferRetryRequest;
import com.homa.payment.usecase.exception.PaymentNotFound;
import com.homa.payment.usecase.ie.HandleCheckoutRejectedIE;
import com.homa.payment.usecase.ie.HandleCheckoutStartedIE;
import com.homa.payment.usecase.ie.HandlePayoutAccountChangedIE;
import com.homa.payment.usecase.ie.HandleReportOpenedIE;
import com.homa.payment.usecase.ie.HandleReportResolvedIE;
import com.homa.payment.usecase.ie.HandleReservationCompletedIE;
import com.homa.payment.usecase.ie.HandleReservationEndedIE;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class PaymentUseCasesTest {

    private static final Money TOTAL = Money.ofSen(22000);

    private final PaymentWorld world = new PaymentWorld();

    private ConfirmPayment confirmer() {
        return new ConfirmPayment(world.paymentRepository, world.ledgerRepository, world.refundIssuer, world.notifier, world.publisher, world.clock);
    }

    private HandleReservationEndedIE endedHandler() {
        return new HandleReservationEndedIE(world.paymentRepository, world.payoutRepository, world.refundIssuer);
    }

    private ReleaseDuePayouts releaser() {
        return new ReleaseDuePayouts(world.payoutRepository, world.openReportCounts, world.payoutAccounts, world.transferer, world.ledgerRepository, world.notifier, world.clock);
    }

    private ReservationEndedIE ended(Money refund, Money earned) {
        return new ReservationEndedIE(UUID.randomUUID(), world.now, "res-1", "aisyah", "kemas-home", "CANCELLED", "CANCELLED_BY_CUSTOMER", refund, earned, true,
                new TimeInterval(at(12, 10, 0), at(12, 14, 0)), at(13, 14, 0));
    }

    private ReservationCompletedIE completed() {
        return new ReservationCompletedIE(UUID.randomUUID(), at(12, 14, 0), "res-1", "aisyah", "kemas-home", TOTAL, at(13, 14, 0), List.of("photo"));
    }

    // ---- paying (RES-7, RES-10, RES-11) ---------------------------------------------------------------------------

    @Test
    @Tag("RES-6")
    @Tag("RES-8")
    void aStartedCheckoutIsRecordedWithItsPlatformFeeAndNotRecordedTwice() {
        HandleCheckoutStartedIE handler = new HandleCheckoutStartedIE(world.paymentRepository);
        CheckoutStartedIE event = new CheckoutStartedIE(UUID.randomUUID(), at(7, 19, 58), "res-1", "aisyah", "kemas-home", TOTAL, 1550);

        handler.handle(event);
        world.payments.put("res-1", world.payments.get("res-1").confirm("c", TOTAL, at(7, 20, 0)).payment());
        handler.handle(event);

        assertThat(world.payments.get("res-1").total()).isEqualTo(TOTAL);
        assertThat(world.payments.get("res-1").platformFeeBasisPoints()).isEqualTo(1550);
        assertThat(world.payments.get("res-1").customerId()).isEqualTo("aisyah");
        assertThat(world.payments.get("res-1").providerId()).isEqualTo("kemas-home");
        assertThat(world.payments.get("res-1").charges()).as("a repeated event doesn't wipe a confirmed payment").hasSize(1);
    }

    @Test
    @Tag("RES-7")
    void startingAPaymentGivesTheAppWhatItNeedsToPayTheTotal() {
        world.checkoutDue("res-1");

        var response = new StartPayment(world.paymentRepository, world.gateway).start(new PaymentStartRequest("res-1"));

        assertThat(response.amount()).isEqualTo(TOTAL);
        assertThat(response.paymentReference()).isEqualTo("secret-for-res-1-22000");
        assertThatThrownBy(() -> new StartPayment(world.paymentRepository, world.gateway).start(new PaymentStartRequest("unknown"))).isInstanceOf(PaymentNotFound.class);
    }

    @Test
    @Tag("RES-7")
    void confirmationPublishesPaymentConfirmedOnce() {
        world.checkoutDue("res-1");

        var response = confirmer().confirm(new PaymentConfirmationRequest("res-1", "fpx-1", TOTAL));

        assertThat(response.counted()).isTrue();
        PaymentConfirmedIE event = world.onlyPublished(PaymentConfirmedIE.class);
        assertThat(event.checkoutId()).isEqualTo("res-1");
        assertThat(event.amount()).isEqualTo(TOTAL);
        assertThat(event.occurredAt()).isEqualTo(at(7, 20, 0));
        assertThat(world.payments.get("res-1").isHeld()).isTrue();
        assertThat(world.ledgerEntry(LedgerEntry.Kind.PAYMENT_HELD)).hasValueSatisfying(e -> {
            assertThat(e.amount()).isEqualTo(TOTAL);
            assertThat(e.providerId()).isEqualTo("kemas-home");
            assertThat(e.reservationId()).isEqualTo("res-1");
        });
        assertThat(world.refunds).isEmpty();
        assertThat(world.notices).isEmpty();
    }

    @Test
    @Tag("RES-11")
    void secondPaymentForSameCheckoutIsRefunded() {
        // Aisyah's card retry confirms at 20:04 and her bank payment at 20:06. The 20:06 payment is refunded.
        world.checkoutDue("res-1");
        world.now = at(7, 20, 4);
        confirmer().confirm(new PaymentConfirmationRequest("res-1", "card-retry", TOTAL));
        world.now = at(7, 20, 6);

        var second = confirmer().confirm(new PaymentConfirmationRequest("res-1", "fpx-1", TOTAL));

        assertThat(second.counted()).isFalse();
        assertThat(world.published(PaymentConfirmedIE.class)).hasSize(1);
        assertThat(world.sentRefunds).containsExactly("fpx-1 22000");
        assertThat(world.refunds).singleElement().satisfies(r -> {
            assertThat(r.status()).isEqualTo(Refund.Status.SENT);
            assertThat(r.reason()).isEqualTo(Refund.Reason.PAYMENT_DID_NOT_COUNT);
            assertThat(r.chargeId()).isEqualTo("fpx-1");
        });
        assertThat(world.notices).containsExactly("customer aisyah told payment refunded res-1");
        assertThat(world.payments.get("res-1").heldCharge()).hasValueSatisfying(c -> assertThat(c.chargeId()).isEqualTo("card-retry"));
    }

    @Test
    @Tag("RES-7")
    void aPaymentForACheckoutNobodyStartedIsNotAccepted() {
        assertThatThrownBy(() -> confirmer().confirm(new PaymentConfirmationRequest("unknown", "x", TOTAL))).isInstanceOf(PaymentNotFound.class);
        assertThat(world.events).isEmpty();
    }

    @Test
    @Tag("RES-10")
    void refundsInFullAndTellsCustomer() {
        // Aisyah and Mei both pay for 2 helpers. Mei's payment confirms second: she gets RM220 back straight away.
        world.held("res-mei", "mei-card");
        world.payments.put("res-mei", world.payments.get("res-mei"));
        var handler = new HandleCheckoutRejectedIE(world.paymentRepository, world.refundIssuer, world.notifier);

        handler.handle(new CheckoutRejectedIE(UUID.randomUUID(), at(7, 20, 2), "res-mei", "aisyah", "CAL-3: no longer fits"));
        handler.handle(new CheckoutRejectedIE(UUID.randomUUID(), at(7, 20, 2), "unknown", "x", "n/a"));
        world.checkoutDue("not-paid-yet");
        handler.handle(new CheckoutRejectedIE(UUID.randomUUID(), at(7, 20, 2), "not-paid-yet", "aisyah", "n/a"));

        assertThat(world.sentRefunds).containsExactly("mei-card 22000");
        assertThat(world.refunds).singleElement().satisfies(r -> assertThat(r.reason()).isEqualTo(Refund.Reason.PAYMENT_DID_NOT_COUNT));
        assertThat(world.notices).containsExactly("customer aisyah told payment refunded res-mei");
    }

    // ---- refunds (CNL-7, CNL-9) ------------------------------------------------------------------------------------

    @Test
    @Tag("CNL-7")
    void sendsRefundAtOnce() {
        // Aisyah's RM170 refund is sent at Friday 22:00, when she cancels.
        world.held("res-1", "fpx-1");
        world.now = at(11, 22, 0);

        endedHandler().handle(ended(Money.ofSen(17000), Money.ofSen(5000)));

        assertThat(world.sentRefunds).containsExactly("fpx-1 17000");
        assertThat(world.refunds).singleElement().satisfies(r -> {
            assertThat(r.status()).isEqualTo(Refund.Status.SENT);
            assertThat(r.decidedAt()).isEqualTo(at(11, 22, 0));
            assertThat(r.settledAt()).isEqualTo(at(11, 22, 0));
            assertThat(r.reason()).isEqualTo(Refund.Reason.RESERVATION_ENDED);
        });
        assertThat(world.ledgerEntry(LedgerEntry.Kind.REFUND_SENT)).hasValueSatisfying(e -> assertThat(e.amount()).isEqualTo(Money.ofSen(17000)));
        assertThat(world.events).isEmpty();
    }

    @Test
    @Tag("CNL-9")
    void failedRefundPublishesRefundFailed() {
        // Aisyah's RM170 refund fails because her card has expired.
        world.held("res-1", "fpx-1");
        world.failingRefunds.add("fpx-1");

        endedHandler().handle(ended(Money.ofSen(17000), Money.ofSen(0)));

        assertThat(world.sentRefunds).isEmpty();
        assertThat(world.refunds).singleElement().satisfies(r -> assertThat(r.status()).isEqualTo(Refund.Status.FAILED));
        RefundFailedIE failed = world.onlyPublished(RefundFailedIE.class);
        assertThat(failed.checkoutId()).isEqualTo("res-1");
        assertThat(failed.customerId()).isEqualTo("aisyah");
        assertThat(failed.amount()).isEqualTo(Money.ofSen(17000));
        assertThat(failed.refundId()).isEqualTo(world.refunds.get(0).id());
        assertThat(world.ledgerEntry(LedgerEntry.Kind.REFUND_SENT)).isEmpty();
    }

    @Test
    @Tag("RES-25")
    void createsWaitingFeePayoutForProvider() {
        // Aisyah's RM50 Friday cancellation fee pays Kemas Home RM42.25 at Sunday 14:00.
        world.held("res-1", "fpx-1");

        endedHandler().handle(ended(Money.ofSen(17000), Money.ofSen(5000)));

        assertThat(world.payouts.values()).singleElement().satisfies(p -> {
            assertThat(p.kind()).isEqualTo(Payout.Kind.FEE);
            assertThat(p.status()).isEqualTo(Payout.Status.WAITING);
            assertThat(p.gross()).isEqualTo(Money.ofSen(5000));
            assertThat(p.net()).isEqualTo(Money.ofSen(4225));
            assertThat(p.releasableAt()).isEqualTo(at(13, 14, 0));
            assertThat(p.providerId()).isEqualTo("kemas-home");
            assertThat(p.reservationId()).isEqualTo("res-1");
        });
    }

    @Test
    @Tag("RES-23")
    void aFullRefundOwesTheProviderNothingAndAFullFeeSendsNoRefund() {
        world.held("res-1", "fpx-1");

        endedHandler().handle(ended(TOTAL, Money.ofSen(0)));
        assertThat(world.payouts).isEmpty();
        assertThat(world.sentRefunds).containsExactly("fpx-1 22000");

        world.sentRefunds.clear();
        endedHandler().handle(ended(Money.ofSen(0), Money.ofSen(7000)));
        assertThat(world.sentRefunds).isEmpty();
        assertThat(world.payouts.values()).singleElement().satisfies(p -> assertThat(p.gross()).isEqualTo(Money.ofSen(7000)));
    }

    @Test
    @Tag("CNL-7")
    void aReservationWhoseCheckoutWasNeverPaidRefundsNothing() {
        world.checkoutDue("res-1");

        endedHandler().handle(ended(TOTAL, Money.ofSen(0)));
        new HandleReservationEndedIE(world.paymentRepository, world.payoutRepository, world.refundIssuer)
                .handle(new ReservationEndedIE(UUID.randomUUID(), world.now, "unknown", "x", "y", "CANCELLED", "X", TOTAL, Money.ofSen(0), true,
                        new TimeInterval(at(12, 10, 0), at(12, 14, 0)), at(13, 14, 0)));

        assertThat(world.refunds).isEmpty();
        assertThat(world.payouts).isEmpty();
    }

    @Test
    @Tag("RPT-7")
    void aWaitingPayoutOfAReservationThatLaterEndsIsVoided() {
        world.held("res-1", "fpx-1");
        new HandleReservationCompletedIE(world.paymentRepository, world.payoutRepository).handle(completed());

        endedHandler().handle(ended(TOTAL, Money.ofSen(0)));

        assertThat(world.payouts.values()).singleElement().satisfies(p -> assertThat(p.status()).isEqualTo(Payout.Status.VOIDED));
        assertThat(world.sentRefunds).containsExactly("fpx-1 22000");
    }

    @Test
    @Tag("RES-23")
    void aPayoutThatIsAlreadyPaidIsLeftAlone() {
        world.held("res-1", "fpx-1");
        world.payouts.put("paid", Payout.waiting("paid", "res-1", "kemas-home", Payout.Kind.RESERVATION, TOTAL, 1550, at(13, 14, 0)).paid(at(13, 14, 0)));

        endedHandler().handle(ended(Money.ofSen(0), Money.ofSen(0)));

        assertThat(world.payouts.get("paid").status()).isEqualTo(Payout.Status.PAID);
    }

    // ---- payouts (RES-23, PRV-9, RES-27) ---------------------------------------------------------------------------

    @Test
    @Tag("RES-23")
    void createsWaitingPayout() {
        world.held("res-1", "fpx-1");

        new HandleReservationCompletedIE(world.paymentRepository, world.payoutRepository).handle(completed());

        assertThat(world.payouts.values()).singleElement().satisfies(p -> {
            assertThat(p.kind()).isEqualTo(Payout.Kind.RESERVATION);
            assertThat(p.status()).isEqualTo(Payout.Status.WAITING);
            assertThat(p.gross()).isEqualTo(TOTAL);
            assertThat(p.fee()).isEqualTo(Money.ofSen(3410));
            assertThat(p.net()).isEqualTo(Money.ofSen(18590));
            assertThat(p.releasableAt()).isEqualTo(at(13, 14, 0));
        });
        new HandleReservationCompletedIE(world.paymentRepository, world.payoutRepository)
                .handle(new ReservationCompletedIE(UUID.randomUUID(), at(12, 14, 0), "unknown", "x", "y", TOTAL, at(13, 14, 0), List.of()));
        assertThat(world.payouts).hasSize(1);
    }

    @Test
    @Tag("RES-23")
    void holdsReservationsPayout() {
        world.held("res-1", "fpx-1");
        new HandleReservationCompletedIE(world.paymentRepository, world.payoutRepository).handle(completed());
        world.accounts.put("kemas-home", true);

        new HandleReportOpenedIE(world.openReportCounts).handle(new ReportOpenedIE(UUID.randomUUID(), at(13, 9, 0), "report-1", "res-1", "CUSTOMER", "OTHER"));
        world.now = at(13, 14, 0);
        assertThat(releaser().releaseDue(new PayoutReleaseRequest()).paid()).isZero();
        assertThat(world.openReports.get("res-1")).isEqualTo(1);

        new HandleReportResolvedIE(world.openReportCounts).handle(new ReportResolvedIE(UUID.randomUUID(), at(13, 15, 0), "report-1", "res-1", "OTHER"));
        world.now = at(13, 15, 0);
        assertThat(releaser().releaseDue(new PayoutReleaseRequest()).paid()).isEqualTo(1);
    }

    @Test
    @Tag("RES-23")
    @Tag("ERN-2")
    void releasesDuePayoutsAndTellsProvider() {
        // With no report, Kemas Home is paid at Sunday 14:00.
        world.held("res-1", "fpx-1");
        new HandleReservationCompletedIE(world.paymentRepository, world.payoutRepository).handle(completed());
        world.accounts.put("kemas-home", true);

        world.now = at(13, 13, 59);
        assertThat(releaser().releaseDue(new PayoutReleaseRequest()).paid()).isZero();
        world.now = at(13, 14, 0);
        var response = releaser().releaseDue(new PayoutReleaseRequest());

        assertThat(response.paid()).isEqualTo(1);
        assertThat(response.retryPending()).isZero();
        assertThat(world.transfers).containsExactly("kemas-home 18590");
        assertThat(world.payouts.values()).singleElement().satisfies(p -> {
            assertThat(p.status()).isEqualTo(Payout.Status.PAID);
            assertThat(p.paidAt()).isEqualTo(at(13, 14, 0));
        });
        assertThat(world.notices).containsExactly("provider kemas-home told payout sent 18590");
        assertThat(world.ledgerEntry(LedgerEntry.Kind.PAYOUT_PAID)).hasValueSatisfying(e -> assertThat(e.amount()).isEqualTo(Money.ofSen(18590)));
        assertThat(releaser().releaseDue(new PayoutReleaseRequest()).paid()).as("paid once").isZero();
    }

    @Test
    @Tag("PRV-9")
    void pausesPayoutsUntilAccountIsVerified() {
        // Kemas Home changes banks on Thursday. Its Sunday payout is paid after the new account is verified on Monday.
        world.held("res-1", "fpx-1");
        new HandleReservationCompletedIE(world.paymentRepository, world.payoutRepository).handle(completed());
        HandlePayoutAccountChangedIE handler = new HandlePayoutAccountChangedIE(world.payoutAccounts);
        handler.handle(new PayoutAccountChangedIE(UUID.randomUUID(), at(10, 9, 0), "kemas-home", "bank-2", false));

        world.now = at(13, 14, 0);
        assertThat(releaser().releaseDue(new PayoutReleaseRequest()).paid()).isZero();
        assertThat(world.transfers).isEmpty();

        handler.handle(new PayoutAccountChangedIE(UUID.randomUUID(), at(14, 10, 0), "kemas-home", "bank-2", true));
        world.now = at(14, 10, 0);
        assertThat(releaser().releaseDue(new PayoutReleaseRequest()).paid()).isEqualTo(1);
    }

    @Test
    @Tag("RES-27")
    void retriesOnceThenPublishesTransferFailed() {
        // A payout to Kemas Home bounces, fails again on the retry, and Support contacts Azman.
        world.held("res-1", "fpx-1");
        new HandleReservationCompletedIE(world.paymentRepository, world.payoutRepository).handle(completed());
        world.accounts.put("kemas-home", true);
        world.now = at(13, 14, 0);
        world.failingTransfers = 2;
        RetryTransfers retrier = new RetryTransfers(world.payoutRepository, world.transferer, world.ledgerRepository, world.notifier, world.publisher, world.clock);

        var first = releaser().releaseDue(new PayoutReleaseRequest());
        assertThat(first.paid()).isZero();
        assertThat(first.retryPending()).isEqualTo(1);
        assertThat(world.payouts.values()).singleElement().satisfies(p -> assertThat(p.status()).isEqualTo(Payout.Status.RETRY_PENDING));
        assertThat(releaser().releaseDue(new PayoutReleaseRequest()).paid()).as("not released twice").isZero();
        assertThat(world.events).isEmpty();

        world.now = at(13, 15, 0);
        var second = retrier.retry(new TransferRetryRequest());
        assertThat(second.paid()).isZero();
        assertThat(second.withSupport()).isEqualTo(1);
        TransferFailedIE failed = world.onlyPublished(TransferFailedIE.class);
        assertThat(failed.reservationId()).isEqualTo("res-1");
        assertThat(failed.providerId()).isEqualTo("kemas-home");
        assertThat(failed.amount()).isEqualTo(Money.ofSen(18590));
        assertThat(world.payouts.values()).singleElement().satisfies(p -> assertThat(p.status()).isEqualTo(Payout.Status.WITH_SUPPORT));
        assertThat(retrier.retry(new TransferRetryRequest()).withSupport()).as("never retried again").isZero();
    }

    @Test
    @Tag("RES-27")
    void aRetryThatSucceedsPaysTheProvider() {
        world.held("res-1", "fpx-1");
        new HandleReservationCompletedIE(world.paymentRepository, world.payoutRepository).handle(completed());
        world.accounts.put("kemas-home", true);
        world.now = at(13, 14, 0);
        world.failingTransfers = 1;
        releaser().releaseDue(new PayoutReleaseRequest());

        var retried = new RetryTransfers(world.payoutRepository, world.transferer, world.ledgerRepository, world.notifier, world.publisher, world.clock)
                .retry(new TransferRetryRequest());

        assertThat(retried.paid()).isEqualTo(1);
        assertThat(world.transfers).containsExactly("kemas-home 18590");
        assertThat(world.payouts.values()).singleElement().satisfies(p -> assertThat(p.status()).isEqualTo(Payout.Status.PAID));
        assertThat(world.notices).containsExactly("provider kemas-home told payout sent 18590");
        assertThat(world.ledgerEntry(LedgerEntry.Kind.PAYOUT_PAID)).isPresent();
        assertThat(world.events).isEmpty();
    }

    // ---- earnings (ERN-1 to ERN-3) -----------------------------------------------------------------------------------

    private ViewEarnings earnings() {
        return new ViewEarnings(world.payoutRepository, world.openReportCounts, world.payoutAccounts, world.ledgerRepository, world.clock);
    }

    @Test
    @Tag("ERN-1")
    void showsAmountFeeAndWhatProviderGets() {
        // Azman sees Aisyah's reservation: RM220, fee RM34.10, he gets RM185.90.
        world.held("res-1", "fpx-1");
        new HandleReservationCompletedIE(world.paymentRepository, world.payoutRepository).handle(completed());

        var earnings = earnings().view(new EarningsRequest("kemas-home", 2026, 12));

        assertThat(earnings.payouts()).singleElement().satisfies(p -> {
            assertThat(p.reservationId()).isEqualTo("res-1");
            assertThat(p.kind()).isEqualTo("RESERVATION");
            assertThat(p.gross()).isEqualTo(Money.ofSen(22000));
            assertThat(p.fee()).isEqualTo(Money.ofSen(3410));
            assertThat(p.net()).isEqualTo(Money.ofSen(18590));
        });
        assertThat(earnings().view(new EarningsRequest("other-provider", 2026, 12)).payouts()).isEmpty();
    }

    @Test
    @Tag("ERN-2")
    void showsPayoutStatus() {
        // On Saturday it shows "Waiting: Protection Window ends Sunday 14:00". After Sunday 14:00 it shows "Paid, Sunday".
        world.held("res-1", "fpx-1");
        new HandleReservationCompletedIE(world.paymentRepository, world.payoutRepository).handle(completed());
        world.accounts.put("kemas-home", true);

        world.now = at(12, 15, 0);
        assertThat(earnings().view(new EarningsRequest("kemas-home", 2026, 12)).payouts()).singleElement().satisfies(p -> {
            assertThat(p.status()).isEqualTo("WAITING");
            assertThat(p.waitingFor()).isEqualTo("PROTECTION_WINDOW");
            assertThat(p.waitsUntil()).isEqualTo(at(13, 14, 0));
            assertThat(p.paidAt()).isNull();
        });

        world.now = at(13, 14, 0);
        new HandleReportOpenedIE(world.openReportCounts).handle(new ReportOpenedIE(UUID.randomUUID(), at(13, 13, 0), "r", "res-1", "CUSTOMER", "OTHER"));
        assertThat(earnings().view(new EarningsRequest("kemas-home", 2026, 12)).payouts()).singleElement().satisfies(p -> {
            assertThat(p.waitingFor()).isEqualTo("OPEN_REPORT");
            assertThat(p.waitsUntil()).isNull();
        });

        new HandleReportResolvedIE(world.openReportCounts).handle(new ReportResolvedIE(UUID.randomUUID(), world.now, "r", "res-1", "OTHER"));
        releaser().releaseDue(new PayoutReleaseRequest());
        assertThat(earnings().view(new EarningsRequest("kemas-home", 2026, 12)).payouts()).singleElement().satisfies(p -> {
            assertThat(p.status()).isEqualTo("PAID");
            assertThat(p.waitingFor()).isNull();
            assertThat(p.paidAt()).isEqualTo(at(13, 14, 0));
        });
    }

    @Test
    @Tag("ERN-2")
    void aVoidedPayoutIsNotShownAndTheNewestComesFirst() {
        world.held("res-1", "fpx-1");
        new HandleReservationCompletedIE(world.paymentRepository, world.payoutRepository).handle(completed());
        endedHandler().handle(ended(TOTAL, Money.ofSen(0)));
        world.payouts.put("older", Payout.waiting("older", "res-0", "kemas-home", Payout.Kind.RESERVATION, TOTAL, 1550, at(6, 14, 0)));
        world.payouts.put("newer", Payout.waiting("newer", "res-2", "kemas-home", Payout.Kind.FEE, Money.ofSen(5000), 1550, at(20, 14, 0)));

        var earnings = earnings().view(new EarningsRequest("kemas-home", 2026, 12));

        assertThat(earnings.payouts()).extracting(p -> p.reservationId()).containsExactly("res-2", "res-0");
    }

    @Test
    @Tag("ERN-3")
    void showsMonthlyPaidTotal() {
        // Ten reservations like Aisyah's in December show 10 x RM185.90 = RM1,859.00.
        for (int i = 0; i < 10; i++) {
            world.ledgerEntries.add(new LedgerEntry("e" + i, at(10 + i, 14, 0), LedgerEntry.Kind.PAYOUT_PAID, "res-" + i, "kemas-home", Money.ofSen(18590)));
        }

        assertThat(earnings().view(new EarningsRequest("kemas-home", 2026, 12)).paidInMonth()).isEqualTo(Money.ofSen(185900));
        assertThat(earnings().view(new EarningsRequest("kemas-home", 2026, 11)).paidInMonth()).isEqualTo(Money.ofSen(0));
    }
}
