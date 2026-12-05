package com.homa.reservation.infra.persistent;

import com.homa.reservation.domain.ReservationId;
import com.homa.reservation.usecase.port.out.OpenReports;
import org.springframework.jdbc.core.simple.JdbcClient;

/** The reports that are open about each reservation, in Postgres. */
public final class JdbcOpenReports implements OpenReports {

    private final JdbcClient jdbc;

    public JdbcOpenReports(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void opened(String reportId, ReservationId reservation) {
        jdbc.sql("""
                        INSERT INTO reservation_open_report (report_id, reservation_id) VALUES (:report, :reservation)
                        ON CONFLICT DO NOTHING""")
                .param("report", reportId)
                .param("reservation", reservation.value())
                .update();
    }

    @Override
    public void resolved(String reportId) {
        jdbc.sql("DELETE FROM reservation_open_report WHERE report_id = :report")
                .param("report", reportId)
                .update();
    }

    @Override
    public boolean anyOpenAbout(ReservationId reservation) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM reservation_open_report WHERE reservation_id = :reservation)")
                .param("reservation", reservation.value())
                .query(Boolean.class)
                .single();
    }
}
