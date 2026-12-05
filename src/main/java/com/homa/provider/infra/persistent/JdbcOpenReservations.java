package com.homa.provider.infra.persistent;

import com.homa.provider.domain.ProviderId;
import com.homa.provider.usecase.port.out.OpenReservationRepository;
import org.springframework.jdbc.core.simple.JdbcClient;

/** The reservations each provider has open, in Postgres. A reservation that ended stays ended, whatever arrives after. */
public final class JdbcOpenReservations implements OpenReservationRepository {

    private final JdbcClient jdbc;

    public JdbcOpenReservations(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void opened(String reservationId, ProviderId provider) {
        jdbc.sql("""
                        INSERT INTO provider_open_reservation (reservation_id, provider_id, open)
                        VALUES (:id, :provider, true)
                        ON CONFLICT (reservation_id) DO NOTHING""")
                .param("id", reservationId)
                .param("provider", provider.value())
                .update();
    }

    @Override
    public void closedOut(String reservationId, ProviderId provider) {
        jdbc.sql("""
                        INSERT INTO provider_open_reservation (reservation_id, provider_id, open)
                        VALUES (:id, :provider, false)
                        ON CONFLICT (reservation_id) DO UPDATE SET open = false""")
                .param("id", reservationId)
                .param("provider", provider.value())
                .update();
    }

    @Override
    public int countFor(ProviderId provider) {
        return jdbc.sql("SELECT count(*) FROM provider_open_reservation WHERE provider_id = :provider AND open")
                .param("provider", provider.value())
                .query(Integer.class)
                .single();
    }
}
