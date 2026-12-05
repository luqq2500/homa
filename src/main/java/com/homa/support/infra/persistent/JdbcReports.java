package com.homa.support.infra.persistent;

import com.homa.shared.persistence.Rows;
import com.homa.support.domain.Answer;
import com.homa.support.domain.Evidence;
import com.homa.support.domain.Location;
import com.homa.support.domain.Party;
import com.homa.support.domain.Report;
import com.homa.support.domain.ReportCategory;
import com.homa.support.domain.ReportId;
import com.homa.support.domain.ReportStatus;
import com.homa.support.domain.ReservationId;
import com.homa.support.usecase.port.out.ReportRepository;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Reports in Postgres, with their answers kept in the order they were given. The row's version says which change it is
 * built on, so a save made on top of a report that has changed since fails and the first change recorded wins.
 */
public final class JdbcReports implements ReportRepository {

    private final JdbcClient jdbc;

    public JdbcReports(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Report> find(ReportId id) {
        return jdbc.sql("SELECT * FROM report WHERE id = :id")
                .param("id", id.value())
                .query((rs, row) -> report(rs))
                .optional();
    }

    @Override
    public void save(Report report) {
        boolean isNew = report.version() == 0;
        Rows.requireOneRow(isNew ? insert(report) : update(report), "Report " + report.id().value());
        int stored = isNew ? 0 : storedAnswers(report);
        List<Answer> answers = report.answers();
        for (int seq = stored; seq < answers.size(); seq++) {
            insertAnswer(report, seq, answers.get(seq));
        }
    }

    private int insert(Report report) {
        Optional<Evidence> media = report.media();
        return jdbc.sql("""
                        INSERT INTO report (id, reservation_id, filer, category, description, photo, photo_latitude,
                                            photo_longitude, filed_at, status, resolution, resolved_at, version)
                        VALUES (:id, :reservation, :filer, :category, :description, :photo, :latitude, :longitude,
                                :filedAt, :status, :resolution, :resolvedAt, 1)
                        ON CONFLICT DO NOTHING""")
                .param("id", report.id().value())
                .param("reservation", report.reservationId().value())
                .param("filer", report.filer().name())
                .param("category", report.category().name())
                .param("description", report.description())
                .param("photo", media.map(Evidence::photo).orElse(null))
                .param("latitude", media.flatMap(Evidence::location).map(Location::latitude).orElse(null))
                .param("longitude", media.flatMap(Evidence::location).map(Location::longitude).orElse(null))
                .param("filedAt", Rows.utc(report.filedAt()))
                .param("status", report.status().name())
                .param("resolution", report.resolution().orElse(null))
                .param("resolvedAt", Rows.utc(report.resolvedAt().orElse(null)))
                .update();
    }

    private int update(Report report) {
        return jdbc.sql("""
                        UPDATE report SET status = :status, resolution = :resolution, resolved_at = :resolvedAt,
                                          version = version + 1
                        WHERE id = :id AND version = :version""")
                .param("id", report.id().value())
                .param("status", report.status().name())
                .param("resolution", report.resolution().orElse(null))
                .param("resolvedAt", Rows.utc(report.resolvedAt().orElse(null)))
                .param("version", report.version())
                .update();
    }

    private int storedAnswers(Report report) {
        return jdbc.sql("SELECT count(*) FROM report_answer WHERE report_id = :id")
                .param("id", report.id().value())
                .query(Integer.class)
                .single();
    }

    private void insertAnswer(Report report, int seq, Answer answer) {
        jdbc.sql("""
                        INSERT INTO report_answer (report_id, seq, answered_by, text, photo, photo_latitude,
                                                   photo_longitude, answered_at)
                        VALUES (:report, :seq, :by, :text, :photo, :latitude, :longitude, :at)""")
                .param("report", report.id().value())
                .param("seq", seq)
                .param("by", answer.by().name())
                .param("text", answer.text())
                .param("photo", answer.evidence().map(Evidence::photo).orElse(null))
                .param("latitude", answer.evidence().flatMap(Evidence::location).map(Location::latitude).orElse(null))
                .param("longitude", answer.evidence().flatMap(Evidence::location).map(Location::longitude).orElse(null))
                .param("at", Rows.utc(answer.at()))
                .update();
    }

    private Report report(ResultSet rs) throws SQLException {
        String id = rs.getString("id");
        return Report.restore(
                new ReportId(id),
                new ReservationId(rs.getString("reservation_id")),
                Party.valueOf(rs.getString("filer")),
                ReportCategory.valueOf(rs.getString("category")),
                rs.getString("description"),
                evidence(rs),
                answersOf(id),
                Rows.instant(rs, "filed_at"),
                ReportStatus.valueOf(rs.getString("status")),
                rs.getString("resolution"),
                Rows.instant(rs, "resolved_at"),
                rs.getLong("version"));
    }

    private List<Answer> answersOf(String reportId) {
        return jdbc.sql("SELECT * FROM report_answer WHERE report_id = :id ORDER BY seq")
                .param("id", reportId)
                .query((rs, row) -> new Answer(
                        Party.valueOf(rs.getString("answered_by")),
                        rs.getString("text"),
                        evidence(rs),
                        Rows.instant(rs, "answered_at")))
                .list();
    }

    private static Optional<Evidence> evidence(ResultSet rs) throws SQLException {
        String photo = rs.getString("photo");
        if (photo == null) {
            return Optional.empty();
        }
        Double latitude = (Double) rs.getObject("photo_latitude");
        Double longitude = (Double) rs.getObject("photo_longitude");
        return Optional.of(
                latitude == null ? Evidence.photo(photo) : Evidence.photoAt(photo, new Location(latitude, longitude)));
    }
}
