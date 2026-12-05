package com.homa.reservation.infra.persistent;

import com.homa.reservation.domain.CustomerId;
import com.homa.reservation.domain.EndCause;
import com.homa.reservation.domain.HomeAddress;
import com.homa.reservation.domain.ProviderId;
import com.homa.reservation.domain.Reservation;
import com.homa.reservation.domain.ReservationId;
import com.homa.reservation.domain.ReservationStatus;
import com.homa.reservation.usecase.port.out.ReservationRepository;
import com.homa.shared.persistence.Rows;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reservations in Postgres, on top of the checkouts they came from. The row's version says which change it is built on,
 * so a save made on top of a reservation that has changed since fails, and the first change recorded wins (CHANGE-3).
 */
public final class JdbcReservations implements ReservationRepository {

    private static final String SELECT = "SELECT r.*, c.* FROM reservation r JOIN checkout c ON c.id = r.id ";

    private final JdbcClient jdbc;
    private final JsonMapper json = JsonMapper.builder().build();

    public JdbcReservations(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Reservation> find(ReservationId id) {
        return jdbc.sql(SELECT + "WHERE r.id = :id")
                .param("id", id.value())
                .query((rs, row) -> reservation(rs))
                .optional();
    }

    @Override
    public void save(Reservation reservation) {
        int changed = reservation.version() == 0 ? insert(reservation) : update(reservation);
        Rows.requireOneRow(changed, "Reservation " + reservation.id().value());
    }

    @Override
    public List<Reservation> findRequestedWithDeadlineReachedBy(Instant now) {
        return jdbc.sql(SELECT + "WHERE r.status = 'REQUESTED' AND r.acceptance_deadline <= :now "
                        + "ORDER BY r.acceptance_deadline, r.id")
                .param("now", Rows.utc(now))
                .query((rs, row) -> reservation(rs))
                .list();
    }

    @Override
    public List<Reservation> findOverdueForCompletion(Instant now) {
        return jdbc.sql(SELECT + "WHERE r.status = 'RESERVED' "
                        + "AND r.reminders_sent < jsonb_array_length(c.completion_reminder_minutes) "
                        + "AND c.job_end + ((c.completion_reminder_minutes ->> r.reminders_sent)::int * INTERVAL '1 minute') <= :now "
                        + "ORDER BY c.job_end, r.id")
                .param("now", Rows.utc(now))
                .query((rs, row) -> reservation(rs))
                .list();
    }

    @Override
    public List<Reservation> findOpenOfProvider(ProviderId provider) {
        return jdbc.sql(SELECT + "WHERE r.status IN ('REQUESTED', 'RESERVED') AND c.provider_id = :provider "
                        + "ORDER BY c.job_start, r.id")
                .param("provider", provider.value())
                .query((rs, row) -> reservation(rs))
                .list();
    }

    @Override
    public List<Reservation> findOfCustomer(CustomerId customer) {
        return jdbc.sql(SELECT + "WHERE c.customer_id = :customer ORDER BY c.job_start, r.id")
                .param("customer", customer.value())
                .query((rs, row) -> reservation(rs))
                .list();
    }

    @Override
    public List<Reservation> findHoldingAddressWithJobEndedBy(Instant before) {
        return jdbc.sql(SELECT + "WHERE c.job_end <= :before AND c.address <> :removed ORDER BY c.job_end, r.id")
                .param("before", Rows.utc(before))
                .param("removed", HomeAddress.REMOVED)
                .query((rs, row) -> reservation(rs))
                .list();
    }

    private int insert(Reservation reservation) {
        return jdbc.sql("""
                        INSERT INTO reservation (id, status, requested_at, acceptance_deadline, ended_at, end_cause,
                                                 after_photos, reminders_sent, version)
                        VALUES (:id, :status, :requestedAt, :deadline, :endedAt, :endCause, CAST(:photos AS jsonb),
                                :reminders, 1)
                        ON CONFLICT (id) DO NOTHING""")
                .param("id", reservation.id().value())
                .param("status", reservation.status().name())
                .param("requestedAt", Rows.utc(reservation.requestedAt()))
                .param("deadline", Rows.utc(reservation.acceptanceDeadline().orElse(null)))
                .param("endedAt", Rows.utc(reservation.endedAt().orElse(null)))
                .param("endCause", reservation.endCause().map(Enum::name).orElse(null))
                .param("photos", json.writeValueAsString(reservation.afterPhotos()))
                .param("reminders", reservation.remindersSent())
                .update();
    }

    private int update(Reservation reservation) {
        int changed = updateReservation(reservation);
        if (changed == 1) {
            jdbc.sql("UPDATE checkout SET address = :address, arrival_note = :arrivalNote WHERE id = :id")
                    .param("id", reservation.id().value())
                    .param("address", reservation.checkout().address().address())
                    .param("arrivalNote", reservation.checkout().address().arrivalNote())
                    .update();
        }
        return changed;
    }

    private int updateReservation(Reservation reservation) {
        return jdbc.sql("""
                        UPDATE reservation SET status = :status, ended_at = :endedAt, end_cause = :endCause,
                                               after_photos = CAST(:photos AS jsonb), reminders_sent = :reminders,
                                               version = version + 1
                        WHERE id = :id AND version = :version""")
                .param("id", reservation.id().value())
                .param("status", reservation.status().name())
                .param("endedAt", Rows.utc(reservation.endedAt().orElse(null)))
                .param("endCause", reservation.endCause().map(Enum::name).orElse(null))
                .param("photos", json.writeValueAsString(reservation.afterPhotos()))
                .param("reminders", reservation.remindersSent())
                .param("version", reservation.version())
                .update();
    }

    private Reservation reservation(ResultSet rs) throws SQLException {
        return Reservation.restore(
                CheckoutRows.checkout(rs, json),
                ReservationStatus.valueOf(rs.getString("status")),
                Rows.instant(rs, "requested_at"),
                Rows.instant(rs, "acceptance_deadline"),
                Rows.instant(rs, "ended_at"),
                Optional.ofNullable(rs.getString("end_cause")).map(EndCause::valueOf).orElse(null),
                json.readValue(rs.getString("after_photos"), new TypeReference<List<String>>() {}),
                rs.getInt("reminders_sent"),
                rs.getLong("version"));
    }
}
