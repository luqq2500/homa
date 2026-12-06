package com.homa.payment.domain;

import com.homa.kernel.Money;
import java.time.Instant;

/** One line of Homa's record of money. It holds no address and no identity number (Compliance list). */
public record LedgerEntry(String id, Instant at, Kind kind, String reservationId, String providerId, Money amount) {

    public enum Kind {
        PAYMENT_HELD,
        REFUND_SENT,
        PAYOUT_PAID
    }
}
