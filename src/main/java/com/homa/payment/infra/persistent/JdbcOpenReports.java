package com.homa.payment.infra.persistent;

import com.homa.payment.domain.ReservationId;
import com.homa.payment.usecase.port.out.OpenReports;
import org.springframework.jdbc.core.simple.JdbcClient;

/** The reports that are open about each reservation, in Postgres. */
public final class JdbcOpenReports implements OpenReports {

    private final JdbcClient jdbc;

    public JdbcOpenReports(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean opened(String reportId, ReservationId reservation) {
        return jdbc.sql("""
                        INSERT INTO payment_open_report (report_id, reservation_id) VALUES (:report, :reservation)
                        ON CONFLICT DO NOTHING""")
                        .param("report", reportId)
                        .param("reservation", reservation.value())
                        .update()
                == 1;
    }

    @Override
    public boolean resolved(String reportId) {
        return jdbc.sql("DELETE FROM payment_open_report WHERE report_id = :report")
                        .param("report", reportId)
                        .update()
                == 1;
    }

    @Override
    public int countFor(ReservationId reservation) {
        return jdbc.sql("SELECT count(*) FROM payment_open_report WHERE reservation_id = :reservation")
                .param("reservation", reservation.value())
                .query(Integer.class)
                .single();
    }
}
