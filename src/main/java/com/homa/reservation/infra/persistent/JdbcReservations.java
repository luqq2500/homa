package com.homa.reservation.infra.persistent;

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
    public List<Reservation> findRequestedWithDeadlineBefore(Instant now) {
        return jdbc.sql(SELECT + "WHERE r.status = 'REQUESTED' AND r.acceptance_deadline < :now "
                        + "ORDER BY r.acceptance_deadline, r.id")
                .param("now", Rows.utc(now))
                .query((rs, row) -> reservation(rs))
                .list();
    }

    private int insert(Reservation reservation) {
        return jdbc.sql("""
                        INSERT INTO reservation (id, status, requested_at, acceptance_deadline, ended_at, version)
                        VALUES (:id, :status, :requestedAt, :deadline, :endedAt, 1)
                        ON CONFLICT (id) DO NOTHING""")
                .param("id", reservation.id().value())
                .param("status", reservation.status().name())
                .param("requestedAt", Rows.utc(reservation.requestedAt()))
                .param("deadline", Rows.utc(reservation.acceptanceDeadline().orElse(null)))
                .param("endedAt", Rows.utc(reservation.endedAt().orElse(null)))
                .update();
    }

    private int update(Reservation reservation) {
        return jdbc.sql("""
                        UPDATE reservation SET status = :status, ended_at = :endedAt, version = version + 1
                        WHERE id = :id AND version = :version""")
                .param("id", reservation.id().value())
                .param("status", reservation.status().name())
                .param("endedAt", Rows.utc(reservation.endedAt().orElse(null)))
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
                rs.getLong("version"));
    }
}
