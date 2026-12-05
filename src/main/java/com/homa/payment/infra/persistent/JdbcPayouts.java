package com.homa.payment.infra.persistent;

import com.homa.kernel.Money;
import com.homa.payment.domain.Payout;
import com.homa.payment.domain.PayoutStatus;
import com.homa.payment.domain.Percentage;
import com.homa.payment.domain.ProviderId;
import com.homa.payment.domain.ReservationId;
import com.homa.payment.usecase.port.out.PayoutRepository;
import com.homa.shared.persistence.Rows;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Payouts in Postgres, one row for each reservation. The row's version says which change it is built on, so a save made
 * on top of a payout that has changed since fails, and a payout is sent once.
 */
public final class JdbcPayouts implements PayoutRepository {

    private final JdbcClient jdbc;

    public JdbcPayouts(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Payout> find(ReservationId reservationId) {
        return jdbc.sql("SELECT * FROM payout WHERE reservation_id = :id")
                .param("id", reservationId.value())
                .query((rs, row) -> payout(rs))
                .optional();
    }

    @Override
    public void save(Payout payout) {
        int changed = payout.version() == 0 ? insert(payout) : update(payout);
        Rows.requireOneRow(changed, "The payout of reservation " + payout.reservationId().value());
    }

    @Override
    public List<Payout> findWaitingToBeSent(Instant now) {
        return jdbc.sql("""
                        SELECT * FROM payout
                        WHERE status = 'WAITING' AND protection_window_end <= :now AND open_reports = 0
                        ORDER BY protection_window_end, reservation_id""")
                .param("now", Rows.utc(now))
                .query((rs, row) -> payout(rs))
                .list();
    }

    @Override
    public List<Payout> findRetrying() {
        return jdbc.sql("SELECT * FROM payout WHERE status = 'RETRYING' ORDER BY reservation_id")
                .query((rs, row) -> payout(rs))
                .list();
    }

    private int insert(Payout payout) {
        return jdbc.sql("""
                        INSERT INTO payout (reservation_id, provider_id, earning_sen, platform_fee_basis_pts,
                                            protection_window_end, open_reports, status, version)
                        VALUES (:id, :provider, :earning, :fee, :windowEnd, :openReports, :status, 1)
                        ON CONFLICT (reservation_id) DO NOTHING""")
                .param("id", payout.reservationId().value())
                .param("provider", payout.providerId().value())
                .param("earning", payout.earning().sen())
                .param("fee", payout.platformFee().basisPoints())
                .param("windowEnd", Rows.utc(payout.protectionWindowEnd()))
                .param("openReports", payout.openReports())
                .param("status", payout.status().name())
                .update();
    }

    private int update(Payout payout) {
        return jdbc.sql("""
                        UPDATE payout SET open_reports = :openReports, status = :status, version = version + 1
                        WHERE reservation_id = :id AND version = :version""")
                .param("id", payout.reservationId().value())
                .param("openReports", payout.openReports())
                .param("status", payout.status().name())
                .param("version", payout.version())
                .update();
    }

    private static Payout payout(ResultSet rs) throws SQLException {
        return Payout.restore(
                new ReservationId(rs.getString("reservation_id")),
                new ProviderId(rs.getString("provider_id")),
                Money.ofSen(rs.getLong("earning_sen")),
                new Percentage(rs.getInt("platform_fee_basis_pts")),
                Rows.instant(rs, "protection_window_end"),
                rs.getInt("open_reports"),
                PayoutStatus.valueOf(rs.getString("status")),
                rs.getLong("version"));
    }
}
