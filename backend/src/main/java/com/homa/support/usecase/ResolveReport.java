package com.homa.support.usecase;

import com.homa.ie.events.ReportResolvedIE;
import com.homa.support.domain.Report;
import com.homa.support.domain.SupportCase;
import com.homa.support.usecase.dto.ReportResolutionRequest;
import com.homa.support.usecase.dto.ReportResolutionResponse;
import com.homa.support.usecase.exception.CaseNotFound;
import com.homa.support.usecase.exception.ReportNotFound;
import com.homa.support.usecase.port.in.ReportResolver;
import com.homa.support.usecase.port.out.ReportRepository;
import com.homa.support.usecase.port.out.SupportCaseRepository;
import com.homa.support.usecase.port.out.SupportIEPublisher;
import com.homa.support.usecase.port.out.SupportNotifier;
import java.time.Clock;
import java.util.UUID;

public final class ResolveReport implements ReportResolver {

    private final ReportRepository reports;
    private final SupportCaseRepository cases;
    private final SupportNotifier notifier;
    private final SupportIEPublisher publisher;
    private final Clock clock;

    public ResolveReport(ReportRepository reports, SupportCaseRepository cases, SupportNotifier notifier, SupportIEPublisher publisher, Clock clock) {
        this.reports = reports;
        this.cases = cases;
        this.notifier = notifier;
        this.publisher = publisher;
        this.clock = clock;
    }

    @Override
    public ReportResolutionResponse resolve(ReportResolutionRequest request) {
        Report report = reports.find(request.reportId()).orElseThrow(() -> new ReportNotFound("No report " + request.reportId()));
        SupportCase supportCase = cases.findBySubject(report.id()).orElseThrow(() -> new CaseNotFound("No case for report " + report.id()));
        Report resolved = report.resolve(Report.Outcome.valueOf(request.outcome()), clock.instant());
        reports.save(resolved);
        cases.save(supportCase.resolvedWith(resolved.outcomeCode()));
        publisher.publish(new ReportResolvedIE(UUID.randomUUID(), clock.instant(), resolved.id(), resolved.reservationId(), resolved.outcomeCode()));
        if (resolved.outcomeCode().equals("OTHER")) {
            // A confirmed no-show is told by Reservation, with its refund or fee; the rest has no money outcome.
            notifier.bothToldReportResolved(resolved);
        }
        return new ReportResolutionResponse(supportCase.id(), resolved.outcomeCode(), resolved.filedBy() == Report.Side.CUSTOMER);
    }
}
