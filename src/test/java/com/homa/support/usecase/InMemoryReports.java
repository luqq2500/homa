package com.homa.support.usecase;

import com.homa.support.domain.Report;
import com.homa.support.domain.ReportId;
import com.homa.support.usecase.port.out.ReportRepository;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** Reports kept in memory. A report is stored and read back as a copy, so a change that is not saved is not kept. */
final class InMemoryReports implements ReportRepository {

    private final Map<ReportId, Report> stored = new LinkedHashMap<>();

    @Override
    public Optional<Report> find(ReportId id) {
        return Optional.ofNullable(stored.get(id)).map(InMemoryReports::copy);
    }

    @Override
    public java.util.List<Report> findAbout(com.homa.support.domain.ReservationId reservation) {
        return stored.values().stream()
                .filter(report -> report.reservationId().equals(reservation))
                .map(InMemoryReports::copy)
                .toList();
    }

    @Override
    public java.util.List<Report> findResolvedHoldingContentFiledBy(java.time.Instant before) {
        return stored.values().stream()
                .filter(report -> report.status() == com.homa.support.domain.ReportStatus.RESOLVED)
                .filter(report -> !report.isAnonymised())
                .filter(report -> !report.filedAt().isAfter(before))
                .map(InMemoryReports::copy)
                .toList();
    }

    @Override
    public void save(Report report) {
        stored.put(report.id(), copy(report));
    }

    int count() {
        return stored.size();
    }

    private static Report copy(Report report) {
        return Report.restore(
                report.id(),
                report.reservationId(),
                report.filer(),
                report.category(),
                report.description(),
                report.media(),
                report.answers(),
                report.filedAt(),
                report.status(),
                report.resolution().orElse(null),
                report.resolvedAt().orElse(null),
                report.version());
    }
}
