package com.homa.support.usecase;

import com.homa.support.domain.Report;
import com.homa.support.usecase.dto.ReportAnswerRequest;
import com.homa.support.usecase.dto.ReportAnswerResponse;
import com.homa.support.usecase.exception.NotInThisReservation;
import com.homa.support.usecase.exception.ReportNotFound;
import com.homa.support.usecase.port.in.ReportAnswerer;
import com.homa.support.usecase.port.out.LiveMediaStore;
import com.homa.support.usecase.port.out.ReportRepository;
import java.time.Clock;

public final class AnswerReport implements ReportAnswerer {

    private final ReportRepository reports;
    private final LiveMediaStore liveMedia;
    private final Clock clock;

    public AnswerReport(ReportRepository reports, LiveMediaStore liveMedia, Clock clock) {
        this.reports = reports;
        this.liveMedia = liveMedia;
        this.clock = clock;
    }

    @Override
    public ReportAnswerResponse answer(ReportAnswerRequest request) {
        Report report = reports.find(request.reportId()).orElseThrow(() -> new ReportNotFound("No report " + request.reportId()));
        Report.Side side = Report.Side.valueOf(request.answeredBy());
        String expected = side == Report.Side.CUSTOMER ? report.customerId() : report.providerId();
        if (!expected.equals(request.answererId())) {
            throw new NotInThisReservation(request.answererId() + " is not the " + side + " of reservation " + report.reservationId());
        }
        Report answered = report.answer(side, request.text(), request.mediaIds(), liveMedia.areAllLive(request.mediaIds()), clock.instant());
        reports.save(answered);
        return new ReportAnswerResponse(answered.answers().size());
    }
}
