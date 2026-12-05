package com.homa.chat.infra.persistent;

import com.homa.chat.usecase.port.out.OpenReports;
import org.springframework.jdbc.core.simple.JdbcClient;

/** The reports that are open about each reservation, in Postgres. */
public final class JdbcOpenReports implements OpenReports {

    private final JdbcClient jdbc;

    public JdbcOpenReports(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void opened(String reportId, String reservationId) {
        jdbc.sql("""
                        INSERT INTO chat_open_report (report_id, reservation_id) VALUES (:report, :reservation)
                        ON CONFLICT DO NOTHING""")
                .param("report", reportId)
                .param("reservation", reservationId)
                .update();
    }

    @Override
    public void resolved(String reportId) {
        jdbc.sql("DELETE FROM chat_open_report WHERE report_id = :report").param("report", reportId).update();
    }

    @Override
    public boolean anyOpenAbout(String reservationId) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM chat_open_report WHERE reservation_id = :reservation)")
                .param("reservation", reservationId)
                .query(Boolean.class)
                .single();
    }
}
