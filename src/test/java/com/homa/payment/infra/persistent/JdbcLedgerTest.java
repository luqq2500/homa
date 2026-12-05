package com.homa.payment.infra.persistent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.kernel.Money;
import com.homa.payment.domain.LedgerEntry;
import com.homa.payment.domain.ReservationId;
import com.homa.testsupport.PostgresTestDatabase;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

class JdbcLedgerTest {

    private static final Instant AT = Instant.parse("2026-12-13T06:00:00Z");

    private final JdbcClient jdbc = JdbcClient.create(PostgresTestDatabase.freshMigratedSchema());
    private final JdbcLedger ledger = new JdbcLedger(jdbc);

    @Test
    @Tag("PAID-2")
    void aLineIsKeptWithItsKindReservationAmountAndTime() {
        LedgerEntry line = LedgerEntry.of(
                LedgerEntry.Kind.PAYOUT_SENT, new ReservationId("reservation-1"), Money.ofSen(18_590), AT);

        ledger.append(line);

        assertThat(jdbc.sql("SELECT id, kind, reservation_id, amount_sen, recorded_at FROM ledger_entry")
                        .query((rs, row) -> List.of(
                                rs.getString("id"),
                                rs.getString("kind"),
                                rs.getString("reservation_id"),
                                rs.getLong("amount_sen"),
                                rs.getTimestamp("recorded_at").toInstant()))
                        .single())
                .containsExactly(line.id(), "PAYOUT_SENT", "reservation-1", 18_590L, AT);
    }

    @Test
    @Tag("PAID-2")
    void theLedgerRefusesToChangeOrDeleteALine() {
        ledger.append(LedgerEntry.of(
                LedgerEntry.Kind.PAYMENT_HELD, new ReservationId("reservation-1"), Money.ofRinggit(220), AT));

        assertThatThrownBy(() -> jdbc.sql("UPDATE ledger_entry SET amount_sen = 1").update())
                .hasMessageContaining("The Ledger is append-only");
        assertThatThrownBy(() -> jdbc.sql("DELETE FROM ledger_entry").update())
                .hasMessageContaining("The Ledger is append-only");
        assertThat(jdbc.sql("SELECT amount_sen FROM ledger_entry").query(Long.class).single()).isEqualTo(22_000L);
    }

    @Test
    @Tag("PAID-2")
    void ledgerHoldsNoAddressOrIdentityNumber() {
        List<String> columns = jdbc.sql("""
                        SELECT column_name FROM information_schema.columns
                        WHERE table_name = 'ledger_entry' AND table_schema = current_schema()
                        ORDER BY column_name""")
                .query(String.class)
                .list();

        assertThat(columns).containsExactly("amount_sen", "id", "kind", "recorded_at", "reservation_id");
        assertThat(columns).noneMatch(name -> name.contains("address") || name.contains("identity") || name.contains("name"));
    }
}
