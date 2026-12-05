package com.homa.support.infra.persistent;

import com.homa.shared.persistence.Rows;
import com.homa.support.domain.CustomerId;
import com.homa.support.domain.ProviderId;
import com.homa.support.domain.ReservationFacts;
import com.homa.support.domain.ReservationId;
import com.homa.support.usecase.port.out.ReservationFactsRepository;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;

/** What Support knows of each reservation, in Postgres. Saving a reservation again replaces what it knew. */
public final class JdbcReservationFacts implements ReservationFactsRepository {

    private final JdbcClient jdbc;

    public JdbcReservationFacts(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<ReservationFacts> find(ReservationId id) {
        return jdbc.sql("SELECT * FROM support_reservation WHERE reservation_id = :id")
                .param("id", id.value())
                .query((rs, row) -> facts(rs))
                .optional();
    }

    private static ReservationFacts facts(ResultSet rs) throws SQLException {
        return new ReservationFacts(
                new ReservationId(rs.getString("reservation_id")),
                new CustomerId(rs.getString("customer_id")),
                rs.getString("customer_account"),
                new ProviderId(rs.getString("provider_id")),
                rs.getString("provider_account"),
                Rows.instant(rs, "job_start"),
                Rows.instant(rs, "protection_window_end"),
                rs.getBoolean("ended_before_start"));
    }

    @Override
    public List<ReservationFacts> findOfCustomer(CustomerId customer) {
        return jdbc.sql("SELECT * FROM support_reservation WHERE customer_id = :customer ORDER BY reservation_id")
                .param("customer", customer.value())
                .query((rs, row) -> facts(rs))
                .list();
    }

    @Override
    public void save(ReservationFacts facts) {
        jdbc.sql("""
                        INSERT INTO support_reservation (reservation_id, customer_id, customer_account, provider_id,
                                                         provider_account, job_start, protection_window_end,
                                                         ended_before_start)
                        VALUES (:id, :customer, :customerAccount, :provider, :providerAccount, :jobStart, :windowEnd,
                                :endedBeforeStart)
                        ON CONFLICT (reservation_id) DO UPDATE SET ended_before_start = EXCLUDED.ended_before_start,
                                                                   customer_account = EXCLUDED.customer_account""")
                .param("id", facts.reservationId().value())
                .param("customer", facts.customerId().value())
                .param("customerAccount", facts.customerAccount())
                .param("provider", facts.providerId().value())
                .param("providerAccount", facts.providerAccount())
                .param("jobStart", Rows.utc(facts.jobStart()))
                .param("windowEnd", Rows.utc(facts.protectionWindowEnd()))
                .param("endedBeforeStart", facts.endedBeforeStart())
                .update();
    }

    @Override
    public boolean knowsProvider(ProviderId provider) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM support_reservation WHERE provider_id = :provider)")
                .param("provider", provider.value())
                .query(Boolean.class)
                .single();
    }
}
