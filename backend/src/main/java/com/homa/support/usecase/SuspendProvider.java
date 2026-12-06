package com.homa.support.usecase;

import com.homa.ie.events.ProviderSuspendedIE;
import com.homa.support.domain.Report;
import com.homa.support.domain.Suspension;
import com.homa.support.usecase.dto.ProviderSuspensionRequest;
import com.homa.support.usecase.dto.ProviderSuspensionResponse;
import com.homa.support.usecase.exception.ReportNotFound;
import com.homa.support.usecase.port.in.ProviderSuspender;
import com.homa.support.usecase.port.out.ReportRepository;
import com.homa.support.usecase.port.out.SupportIEPublisher;
import com.homa.support.usecase.port.out.SupportNotifier;
import com.homa.support.usecase.port.out.SuspensionRepository;
import java.time.Clock;
import java.util.UUID;

public final class SuspendProvider implements ProviderSuspender {

    private final ReportRepository reports;
    private final SuspensionRepository suspensions;
    private final SupportNotifier notifier;
    private final SupportIEPublisher publisher;
    private final Clock clock;

    public SuspendProvider(ReportRepository reports, SuspensionRepository suspensions, SupportNotifier notifier, SupportIEPublisher publisher, Clock clock) {
        this.reports = reports;
        this.suspensions = suspensions;
        this.notifier = notifier;
        this.publisher = publisher;
        this.clock = clock;
    }

    @Override
    public ProviderSuspensionResponse suspend(ProviderSuspensionRequest request) {
        Report report = reports.find(request.reportId()).orElseThrow(() -> new ReportNotFound("No report " + request.reportId()));
        String providerId = report.providerId();
        if (suspensions.activeOf(providerId).isPresent()) {
            throw new com.homa.support.domain.exception.RuleViolation("RPT-12", "Provider " + providerId + " is already suspended");
        }
        Suspension suspension = Suspension.suspend(UUID.randomUUID().toString(), providerId, report, clock.instant());
        suspensions.save(suspension);
        publisher.publish(new ProviderSuspendedIE(UUID.randomUUID(), clock.instant(), providerId, report.id()));
        notifier.providerToldSuspended(providerId);
        return new ProviderSuspensionResponse(suspension.id(), providerId);
    }
}
