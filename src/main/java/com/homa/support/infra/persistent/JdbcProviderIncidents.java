package com.homa.support.infra.persistent;

import com.homa.shared.persistence.Rows;
import com.homa.support.domain.ProviderId;
import com.homa.support.usecase.port.out.ProviderIncidents;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;

/** A provider's incidents in Postgres. A reservation counts once for each kind: a second record of it changes nothing. */
public final class JdbcProviderIncidents implements ProviderIncidents {

    private final JdbcClient jdbc;

    public JdbcProviderIncidents(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void record(ProviderId provider, Incident incident) {
        jdbc.sql("""
                        INSERT INTO support_incident (kind, reservation_id, provider_id, occurred_at)
                        VALUES (:kind, :reservation, :provider, :at)
                        ON CONFLICT DO NOTHING""")
                .param("kind", incident.kind().name())
                .param("reservation", incident.reservationId())
                .param("provider", provider.value())
                .param("at", Rows.utc(incident.at()))
                .update();
    }

    @Override
    public List<Incident> of(ProviderId provider) {
        return jdbc.sql("SELECT * FROM support_incident WHERE provider_id = :provider ORDER BY occurred_at, reservation_id")
                .param("provider", provider.value())
                .query((rs, row) -> new Incident(
                        Kind.valueOf(rs.getString("kind")), rs.getString("reservation_id"), Rows.instant(rs, "occurred_at")))
                .list();
    }
}
