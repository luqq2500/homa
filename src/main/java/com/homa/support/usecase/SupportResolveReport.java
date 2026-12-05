package com.homa.support.usecase;

import com.homa.ie.events.ReportResolvedIE;
import com.homa.support.domain.Report;
import com.homa.support.domain.ReportId;
import com.homa.support.usecase.dto.ResolveReportRequest;
import com.homa.support.usecase.dto.ResolveReportResponse;
import com.homa.support.usecase.exception.ReportNotFound;
import com.homa.support.usecase.port.in.ReportResolver;
import com.homa.support.usecase.port.out.ReportRepository;
import com.homa.support.usecase.port.out.SupportIEPublisher;
import java.time.Clock;
import java.util.UUID;

/**
 * Support settles a report case by case. Homa pays nothing for it, so only the report's resolution is announced and the
 * reservation's payout is free to go (REPORT-9, PAID-2). Who counts as Support is decided where the request enters.
 */
public final class SupportResolveReport implements ReportResolver {

    private final ReportRepository reports;
    private final SupportIEPublisher publisher;
    private final Clock clock;

    public SupportResolveReport(ReportRepository reports, SupportIEPublisher publisher, Clock clock) {
        this.reports = reports;
        this.publisher = publisher;
        this.clock = clock;
    }

    @Override
    public ResolveReportResponse resolve(ResolveReportRequest request) {
        Report report = reports.find(new ReportId(request.reportId()))
                .orElseThrow(() -> new ReportNotFound("There is no report " + request.reportId()));
        report.resolve(request.resolution(), clock.instant());
        reports.save(report);
        publisher.publish(new ReportResolvedIE(
                UUID.randomUUID().toString(), clock.instant(), report.id().value(), report.reservationId().value()));
        return new ResolveReportResponse(report.id().value(), report.status().name());
    }
}
