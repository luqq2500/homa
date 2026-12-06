package com.homa.support.usecase;

import com.homa.ie.events.ReportOpenedIE;
import com.homa.support.domain.Party;
import com.homa.support.domain.Report;
import com.homa.support.domain.ReportCategory;
import com.homa.support.domain.ReservationFacts;
import com.homa.support.domain.ReservationId;
import com.homa.support.usecase.dto.FileReportRequest;
import com.homa.support.usecase.dto.FileReportResponse;
import com.homa.support.usecase.exception.PhotoNotUploaded;
import com.homa.support.usecase.exception.ReservationNotFound;
import com.homa.support.usecase.port.in.ReportFiler;
import com.homa.support.usecase.port.out.MediaStore;
import com.homa.support.usecase.port.out.ReportRepository;
import com.homa.support.usecase.port.out.ReservationFactsRepository;
import com.homa.support.usecase.port.out.SupportIEPublisher;
import java.time.Clock;
import java.util.UUID;

/**
 * The customer or the provider of a reservation reports a problem with it. Only they can; for anyone else the
 * reservation does not exist. The report decides whether it can be made now and in that category (REPORT-1 to REPORT-4,
 * REPORT-8), and Payment is told, so the payout waits (PAID-2).
 */
public final class PartyFileReport implements ReportFiler {

    private final ReservationFactsRepository facts;
    private final ReportRepository reports;
    private final SupportIEPublisher publisher;
    private final MediaStore media;
    private final Clock clock;

    public PartyFileReport(
            ReservationFactsRepository facts,
            ReportRepository reports,
            SupportIEPublisher publisher,
            MediaStore media,
            Clock clock) {
        this.facts = facts;
        this.reports = reports;
        this.publisher = publisher;
        this.media = media;
        this.clock = clock;
    }

    @Override
    public FileReportResponse file(FileReportRequest request) {
        ReservationFacts reservation = facts.find(new ReservationId(request.reservationId()))
                .filter(known -> known.partyOf(request.account()).isPresent())
                .orElseThrow(() -> new ReservationNotFound("There is no reservation " + request.reservationId() + " for you"));
        Party filer = reservation.partyOf(request.account()).orElseThrow();
        Report report = Report.file(
                reservation,
                filer,
                request.category() == null ? null : ReportCategory.valueOf(request.category()),
                request.description(),
                PhotoEvidence.of(request.photo(), request.latitude(), request.longitude()),
                clock.instant());
        PhotoEvidence.requireUploaded(media, reservation.reservationId().value(), request.photo());
        reports.save(report);
        publisher.publish(new ReportOpenedIE(
                UUID.randomUUID().toString(), clock.instant(), report.id().value(), report.reservationId().value()));
        return new FileReportResponse(
                report.id().value(), report.reservationId().value(), report.category().name(), report.status().name());
    }
}
