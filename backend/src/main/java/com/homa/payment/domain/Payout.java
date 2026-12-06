package com.homa.payment.domain;

import com.homa.kernel.Money;
import com.homa.payment.domain.exception.RuleViolation;
import java.time.Instant;
import java.util.Optional;

/**
 * What a provider earns from a reservation, or from a fee a customer owes it (RES-25), less Homa's platform fee (RES-24).
 * It is released when the Protection Window has ended, every report is resolved and the payout account is verified
 * (RES-23, PRV-9). A failed transfer is retried once; if it fails again, Support takes over (RES-27).
 */
public record Payout(
        String id,
        String reservationId,
        String providerId,
        Kind kind,
        Money gross,
        int feeBasisPoints,
        Money fee,
        Money net,
        Instant releasableAt,
        Status status,
        int transferAttempts,
        Instant paidAt) {

    public enum Kind {
        /** A Completed reservation's Total (RES-23). */
        RESERVATION,
        /** A cancellation or no-show fee the customer owes the provider (RES-25). */
        FEE
    }

    public enum Status {
        WAITING,
        RETRY_PENDING,
        PAID,
        WITH_SUPPORT,
        VOIDED
    }

    /** Why a payout isn't paid yet (ERN-2). */
    public enum WaitReason {
        PROTECTION_WINDOW,
        OPEN_REPORT,
        PAYOUT_ACCOUNT_NOT_VERIFIED
    }

    /** A payout that waits for the end of the Protection Window; the fee is 15.5% of the gross, rounded once (RES-24, RES-26). */
    public static Payout waiting(String id, String reservationId, String providerId, Kind kind, Money gross, int feeBasisPoints, Instant protectionWindowEnd) {
        Money fee = gross.multipliedBy(feeBasisPoints, 10000);
        return new Payout(id, reservationId, providerId, kind, gross, feeBasisPoints, fee, gross.minus(fee), protectionWindowEnd, Status.WAITING, 0, null);
    }

    /** What a waiting payout waits for now: the Protection Window first, then open reports, then the payout account. */
    public Optional<WaitReason> waitingFor(Instant now, int openReports, boolean payoutAccountVerified) {
        if (status != Status.WAITING) {
            return Optional.empty();
        }
        if (now.isBefore(releasableAt)) {
            return Optional.of(WaitReason.PROTECTION_WINDOW);
        }
        if (openReports > 0) {
            return Optional.of(WaitReason.OPEN_REPORT);
        }
        if (!payoutAccountVerified) {
            return Optional.of(WaitReason.PAYOUT_ACCOUNT_NOT_VERIFIED);
        }
        return Optional.empty();
    }

    public boolean isDue(Instant now, int openReports, boolean payoutAccountVerified) {
        return status == Status.WAITING && waitingFor(now, openReports, payoutAccountVerified).isEmpty();
    }

    public Payout paid(Instant at) {
        if (status != Status.WAITING && status != Status.RETRY_PENDING) {
            throw new RuleViolation("RES-23", "Only a waiting payout is paid, and this one is " + status);
        }
        return new Payout(id, reservationId, providerId, kind, gross, feeBasisPoints, fee, net, releasableAt, Status.PAID, transferAttempts + 1, at);
    }

    /** The first failed transfer is retried once; the second goes to Support (RES-27). */
    public Payout transferFailed() {
        if (status != Status.WAITING && status != Status.RETRY_PENDING) {
            throw new RuleViolation("RES-27", "Only a payout being transferred can fail, and this one is " + status);
        }
        Status next = status == Status.WAITING ? Status.RETRY_PENDING : Status.WITH_SUPPORT;
        return new Payout(id, reservationId, providerId, kind, gross, feeBasisPoints, fee, net, releasableAt, next, transferAttempts + 1, null);
    }

    /** A reservation that ends after it was completed, such as a confirmed Provider No Show (RPT-7), earns nothing. */
    public Payout voided() {
        if (status != Status.WAITING) {
            throw new RuleViolation("RPT-7", "Only a waiting payout is voided, and this one is " + status);
        }
        return new Payout(id, reservationId, providerId, kind, gross, feeBasisPoints, fee, net, releasableAt, Status.VOIDED, transferAttempts, null);
    }
}
