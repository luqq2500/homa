package com.homa.support.usecase;

import com.homa.support.domain.Party;
import com.homa.support.domain.Report;
import com.homa.support.domain.ReportId;
import com.homa.support.domain.ReservationFacts;
import com.homa.support.usecase.dto.AnswerReportRequest;
import com.homa.support.usecase.dto.AnswerReportResponse;
import com.homa.support.usecase.exception.ReportNotFound;
import com.homa.support.usecase.port.in.ReportAnswerer;
import com.homa.support.usecase.port.out.MediaStore;
import com.homa.support.usecase.port.out.ReportRepository;
import com.homa.support.usecase.port.out.ReservationFactsRepository;
import java.time.Clock;

/**
 * The other side of a report answers it, with a photo and its location if it has them (REPORT-5). A report about
 * someone else's reservation does not exist for the person asking.
 */
public final class PartyAnswerReport implements ReportAnswerer {

    private final ReportRepository reports;
    private final ReservationFactsRepository facts;
    private final MediaStore media;
    private final Clock clock;

    public PartyAnswerReport(
            ReportRepository reports, ReservationFactsRepository facts, MediaStore media, Clock clock) {
        this.reports = reports;
        this.facts = facts;
        this.media = media;
        this.clock = clock;
    }

    @Override
    public AnswerReportResponse answer(AnswerReportRequest request) {
        Report report = reports.find(new ReportId(request.reportId())).orElseThrow(() -> notFound(request.reportId()));
        Party answerer = facts.find(report.reservationId())
                .flatMap(reservation -> reservation.partyOf(request.account()))
                .orElseThrow(() -> notFound(request.reportId()));
        report.answer(
                answerer,
                request.text(),
                PhotoEvidence.of(request.photo(), request.latitude(), request.longitude()),
                clock.instant());
        PhotoEvidence.requireUploaded(media, report.reservationId().value(), request.photo());
        reports.save(report);
        return new AnswerReportResponse(report.id().value(), report.answers().size());
    }

    private static ReportNotFound notFound(String reportId) {
        return new ReportNotFound("There is no report " + reportId + " for you");
    }
}
