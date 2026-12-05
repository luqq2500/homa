package com.homa.payment.domain;

import com.homa.kernel.Money;
import com.homa.payment.domain.exception.PaymentRuleViolation;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * One line of Homa's Ledger: money that came in, went back to a customer or went out to a provider, for one reservation.
 * The Ledger is append-only and kept for 7 years (Compliance), so a line holds only IDs and an amount: no name, address
 * or identity number, and nothing in the Payment context can change or delete one.
 */
public final class LedgerEntry {

    /** What the money did: it was paid in and held, sent back to the customer, or sent to the provider. */
    public enum Kind {
        PAYMENT_HELD,
        REFUND_SENT,
        PAYOUT_SENT
    }

    private final String id;
    private final Kind kind;
    private final ReservationId reservationId;
    private final Money amount;
    private final Instant recordedAt;

    private LedgerEntry(String id, Kind kind, ReservationId reservationId, Money amount, Instant recordedAt) {
        this.id = Objects.requireNonNull(id, "id");
        this.kind = Objects.requireNonNull(kind, "kind");
        this.reservationId = Objects.requireNonNull(reservationId, "reservationId");
        this.amount = Objects.requireNonNull(amount, "amount");
        if (amount.sen() <= 0) {
            throw new PaymentRuleViolation("A Ledger line is for an amount above zero");
        }
        this.recordedAt = Objects.requireNonNull(recordedAt, "recordedAt");
    }

    /** A new line, with its own ID. */
    public static LedgerEntry of(Kind kind, ReservationId reservationId, Money amount, Instant at) {
        return new LedgerEntry(UUID.randomUUID().toString(), kind, reservationId, amount, at);
    }

    /** A line read back from storage. */
    public static LedgerEntry restore(String id, Kind kind, ReservationId reservationId, Money amount, Instant at) {
        return new LedgerEntry(id, kind, reservationId, amount, at);
    }

    public String id() {
        return id;
    }

    public Kind kind() {
        return kind;
    }

    public ReservationId reservationId() {
        return reservationId;
    }

    public Money amount() {
        return amount;
    }

    public Instant recordedAt() {
        return recordedAt;
    }
}
