package com.homa.payment.infra.persistent;

import com.homa.payment.domain.LedgerEntry;
import com.homa.payment.usecase.port.out.Ledger;
import com.homa.shared.persistence.Rows;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Homa's Ledger in Postgres. It only adds lines, and the table itself refuses to change or delete one. */
public final class JdbcLedger implements Ledger {

    private final JdbcClient jdbc;

    public JdbcLedger(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void append(LedgerEntry entry) {
        jdbc.sql("""
                        INSERT INTO ledger_entry (id, kind, reservation_id, amount_sen, recorded_at)
                        VALUES (:id, :kind, :reservation, :amount, :recordedAt)""")
                .param("id", entry.id())
                .param("kind", entry.kind().name())
                .param("reservation", entry.reservationId().value())
                .param("amount", entry.amount().sen())
                .param("recordedAt", Rows.utc(entry.recordedAt()))
                .update();
    }
}
