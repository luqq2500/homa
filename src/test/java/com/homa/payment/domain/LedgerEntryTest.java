package com.homa.payment.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.kernel.Money;
import com.homa.payment.domain.exception.PaymentRuleViolation;
import java.time.Instant;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class LedgerEntryTest {

    private static final Instant AT = Instant.parse("2026-12-13T06:00:00Z");
    private static final ReservationId RESERVATION = new ReservationId("reservation-1");

    @Test
    @Tag("PAID-2")
    void aLedgerLineHoldsOnlyTheKindTheReservationTheAmountAndWhen() {
        LedgerEntry line = LedgerEntry.of(LedgerEntry.Kind.PAYOUT_SENT, RESERVATION, Money.ofSen(18_590), AT);

        assertThat(line.kind()).isEqualTo(LedgerEntry.Kind.PAYOUT_SENT);
        assertThat(line.reservationId()).isEqualTo(RESERVATION);
        assertThat(line.amount()).isEqualTo(Money.ofSen(18_590));
        assertThat(line.recordedAt()).isEqualTo(AT);
        assertThat(line.id()).isNotBlank();
    }

    @Test
    @Tag("PAID-2")
    void everyNewLineHasItsOwnId() {
        LedgerEntry first = LedgerEntry.of(LedgerEntry.Kind.REFUND_SENT, RESERVATION, Money.ofSen(100), AT);
        LedgerEntry second = LedgerEntry.of(LedgerEntry.Kind.REFUND_SENT, RESERVATION, Money.ofSen(100), AT);

        assertThat(first.id()).isNotEqualTo(second.id());
    }

    @Test
    @Tag("PAID-2")
    void aLineIsForAnAmountAboveZero() {
        assertThatThrownBy(() -> LedgerEntry.of(LedgerEntry.Kind.PAYMENT_HELD, RESERVATION, Money.ofSen(0), AT))
                .isInstanceOf(PaymentRuleViolation.class)
                .hasMessage("A Ledger line is for an amount above zero");
    }

    @Test
    @Tag("PAID-2")
    void aStoredLineComesBackAsItWas() {
        LedgerEntry line = LedgerEntry.restore("line-1", LedgerEntry.Kind.PAYMENT_HELD, RESERVATION, Money.ofRinggit(220), AT);

        assertThat(line.id()).isEqualTo("line-1");
        assertThat(line.kind()).isEqualTo(LedgerEntry.Kind.PAYMENT_HELD);
        assertThat(line.amount()).isEqualTo(Money.ofRinggit(220));
    }
}
