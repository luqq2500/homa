package com.homa.payment.domain;

import com.homa.kernel.Money;
import com.homa.payment.domain.exception.PaymentRuleViolation;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * What a provider is owed for a reservation: the earning of a Completed job, or the fee a customer owes for a late
 * cancellation or a no-show. Homa keeps its platform fee of every payout, fee payouts included (PAID-3), and each line
 * is rounded once, half up (PAID-5).
 *
 * <p>A payout waits. It is sent when the Protection Window has ended, every report is resolved, and the provider has a
 * verified payout account (PAID-2, PAID-4, SETUP-7). A job's payout exists only once the job is Completed, because it
 * is made from that news. A transfer that fails is tried once more, and when that fails too, Support takes over (PAID-6).
 *
 * <p>Two changes that arrive together are decided by the order they are recorded in: {@link #version()} is how the
 * store tells.
 */
public final class Payout {

    /**
     * Homa's platform fee now: 15.5% of every payout to a provider (PAID-3). A payout keeps the fee it was made with, so
     * a later change never touches a payout that exists (D7).
     */
    public static final Percentage PLATFORM_FEE = new Percentage(1_550);

    private final ReservationId reservationId;
    private final ProviderId providerId;
    private final Money earning;
    private final Percentage platformFee;
    private final Instant protectionWindowEnd;
    private int openReports;
    private PayoutStatus status;
    private final long version;

    private Payout(
            ReservationId reservationId,
            ProviderId providerId,
            Money earning,
            Percentage platformFee,
            Instant protectionWindowEnd,
            int openReports,
            PayoutStatus status,
            long version) {
        this.reservationId = Objects.requireNonNull(reservationId, "reservationId");
        this.providerId = Objects.requireNonNull(providerId, "providerId");
        this.earning = Objects.requireNonNull(earning, "earning");
        if (earning.sen() == 0) {
            throw new IllegalArgumentException("A payout is for more than nothing");
        }
        this.platformFee = Objects.requireNonNull(platformFee, "platformFee");
        this.protectionWindowEnd = Objects.requireNonNull(protectionWindowEnd, "protectionWindowEnd");
        if (openReports < 0) {
            throw new IllegalArgumentException("A payout cannot have fewer than no open reports");
        }
        this.openReports = openReports;
        this.status = Objects.requireNonNull(status, "status");
        this.version = version;
    }

    /** A provider is owed {@code earning} for a reservation, once its Protection Window ends at {@code protectionWindowEnd}. */
    public static Payout waitingFor(
            ReservationId reservationId, ProviderId providerId, Money earning, Instant protectionWindowEnd) {
        return waitingFor(reservationId, providerId, earning, protectionWindowEnd, 0);
    }

    /**
     * As above, for a reservation that already has {@code openReports} reports open, because they were filed before its
     * payout existed (PAID-2).
     */
    public static Payout waitingFor(
            ReservationId reservationId,
            ProviderId providerId,
            Money earning,
            Instant protectionWindowEnd,
            int openReports) {
        return new Payout(
                reservationId, providerId, earning, PLATFORM_FEE, protectionWindowEnd, openReports, PayoutStatus.WAITING, 0);
    }

    /** Rebuilds a stored payout. */
    public static Payout restore(
            ReservationId reservationId,
            ProviderId providerId,
            Money earning,
            Percentage platformFee,
            Instant protectionWindowEnd,
            int openReports,
            PayoutStatus status,
            long version) {
        return new Payout(reservationId, providerId, earning, platformFee, protectionWindowEnd, openReports, status, version);
    }

    /** Homa's platform fee of this payout, rounded once (PAID-3, PAID-5). */
    public Money fee() {
        return platformFee.of(earning);
    }

    /** What the provider is paid: the earning less the platform fee. */
    public Money net() {
        return earning.minus(fee());
    }

    /**
     * What to send to {@code account} now, or nothing while something holds the payout back: the Protection Window has
     * not ended, a report is open, the account is not verified, or the payout was sent already or is with Support
     * (PAID-2, PAID-4, SETUP-7).
     */
    public Optional<Money> amountToSend(Instant now, PayoutAccount account) {
        if (!account.providerId().equals(providerId)) {
            throw new PaymentRuleViolation("That payout account is not this provider's");
        }
        return waitingToBeSent() && nothingHoldsItBack(now, account) ? Optional.of(net()) : Optional.empty();
    }

    private boolean waitingToBeSent() {
        return status == PayoutStatus.WAITING || status == PayoutStatus.RETRYING;
    }

    private boolean nothingHoldsItBack(Instant now, PayoutAccount account) {
        return !now.isBefore(protectionWindowEnd) && openReports == 0 && account.verified();
    }

    /** The transfer went through. */
    public void sent() {
        requireWaitingToBeSent();
        status = PayoutStatus.RELEASED;
    }

    /** The transfer failed: it is tried once more, and when that fails too, Support takes over (PAID-6). */
    public void transferFailed() {
        requireWaitingToBeSent();
        status = status == PayoutStatus.WAITING ? PayoutStatus.RETRYING : PayoutStatus.NEEDS_SUPPORT;
    }

    private void requireWaitingToBeSent() {
        if (!waitingToBeSent()) {
            throw new PaymentRuleViolation("Only a payout that waits to be sent can be sent. This one is " + status.label());
        }
    }

    /**
     * A confirmed Provider No Show cancelled a reservation that was already Completed, so the provider earns nothing and
     * the payout is not sent (REPORT-7). A payout that was already sent cannot be taken back.
     */
    public void cancel() {
        if (status == PayoutStatus.RELEASED) {
            throw new PaymentRuleViolation("A payout that was sent cannot be cancelled");
        }
        status = PayoutStatus.CANCELLED;
    }

    /** A report was opened about the reservation: the payout waits for it to be resolved (PAID-2). */
    public void reportOpened() {
        openReports++;
    }

    /** A report about the reservation was resolved. */
    public void reportResolved() {
        if (openReports == 0) {
            throw new PaymentRuleViolation("No report is open for this payout");
        }
        openReports--;
    }

    public ReservationId reservationId() {
        return reservationId;
    }

    public ProviderId providerId() {
        return providerId;
    }

    public Money earning() {
        return earning;
    }

    public Percentage platformFee() {
        return platformFee;
    }

    public Instant protectionWindowEnd() {
        return protectionWindowEnd;
    }

    public int openReports() {
        return openReports;
    }

    public PayoutStatus status() {
        return status;
    }

    public long version() {
        return version;
    }
}
