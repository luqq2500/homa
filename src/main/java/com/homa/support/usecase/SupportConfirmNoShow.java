package com.homa.support.usecase;

import com.homa.ie.events.NoShowConfirmedIE;
import com.homa.ie.events.ReportResolvedIE;
import com.homa.support.domain.Party;
import com.homa.support.domain.Report;
import com.homa.support.domain.ReportId;
import com.homa.support.domain.ReservationFacts;
import com.homa.support.usecase.dto.ConfirmNoShowRequest;
import com.homa.support.usecase.dto.ConfirmNoShowResponse;
import com.homa.support.usecase.exception.ReportNotFound;
import com.homa.support.usecase.exception.ReservationNotFound;
import com.homa.support.usecase.port.in.NoShowConfirmer;
import com.homa.support.usecase.port.out.ProviderIncidents;
import com.homa.support.usecase.port.out.ReportRepository;
import com.homa.support.usecase.port.out.ReservationFactsRepository;
import com.homa.support.usecase.port.out.SupportIEPublisher;
import java.time.Clock;
import java.util.UUID;

/**
 * Support confirms the no-show a report is about. The report is resolved, Reservation is told who did not come and works
 * out what each side gets, and a Provider No Show counts toward a suspension (REPORT-5 to REPORT-8, REPORT-10). Who
 * counts as Support is decided where the request enters.
 */
public final class SupportConfirmNoShow implements NoShowConfirmer {

    private final ReportRepository reports;
    private final ReservationFactsRepository facts;
    private final ProviderIncidents incidents;
    private final SupportIEPublisher publisher;
    private final Clock clock;

    public SupportConfirmNoShow(
            ReportRepository reports,
            ReservationFactsRepository facts,
            ProviderIncidents incidents,
            SupportIEPublisher publisher,
            Clock clock) {
        this.reports = reports;
        this.facts = facts;
        this.incidents = incidents;
        this.publisher = publisher;
        this.clock = clock;
    }

    @Override
    public ConfirmNoShowResponse confirm(ConfirmNoShowRequest request) {
        Report report = reports.find(new ReportId(request.reportId()))
                .orElseThrow(() -> new ReportNotFound("There is no report " + request.reportId()));
        ReservationFacts reservation = facts.find(report.reservationId())
                .orElseThrow(() -> new ReservationNotFound("There is no reservation " + report.reservationId().value()));
        Party noShow = report.confirmNoShow(clock.instant());
        reports.save(report);
        if (noShow == Party.PROVIDER) {
            incidents.record(
                    reservation.providerId(),
                    new ProviderIncidents.Incident(
                            ProviderIncidents.Kind.NO_SHOW, report.reservationId().value(), clock.instant()));
        }
        publisher.publish(new NoShowConfirmedIE(
                UUID.randomUUID().toString(), clock.instant(), report.reservationId().value(), noShow.name()));
        publisher.publish(new ReportResolvedIE(
                UUID.randomUUID().toString(), clock.instant(), report.id().value(), report.reservationId().value()));
        return new ConfirmNoShowResponse(report.id().value(), report.reservationId().value(), noShow.name());
    }
}
