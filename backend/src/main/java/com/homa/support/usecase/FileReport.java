package com.homa.support.usecase;

import com.homa.ie.events.ReportOpenedIE;
import com.homa.support.domain.Report;
import com.homa.support.domain.ReservationFacts;
import com.homa.support.domain.SupportCase;
import com.homa.support.usecase.dto.ReportFilingRequest;
import com.homa.support.usecase.dto.ReportFilingResponse;
import com.homa.support.usecase.exception.NotInThisReservation;
import com.homa.support.usecase.exception.ReservationUnknown;
import com.homa.support.usecase.port.in.ReportFiler;
import com.homa.support.usecase.port.out.LiveMediaStore;
import com.homa.support.usecase.port.out.ReportRepository;
import com.homa.support.usecase.port.out.ReservationFactsRepository;
import com.homa.support.usecase.port.out.SupportIEPublisher;
import com.homa.support.usecase.port.out.SupportNotifier;
import java.time.Clock;
import java.util.UUID;

public final class FileReport implements ReportFiler {

    private final ReservationFactsRepository reservations;
    private final ReportRepository reports;
    private final LiveMediaStore liveMedia;
    private final CaseOpener caseOpener;
    private final SupportNotifier notifier;
    private final SupportIEPublisher publisher;
    private final Clock clock;

    public FileReport(
            ReservationFactsRepository reservations,
            ReportRepository reports,
            LiveMediaStore liveMedia,
            CaseOpener caseOpener,
            SupportNotifier notifier,
            SupportIEPublisher publisher,
            Clock clock) {
        this.reservations = reservations;
        this.reports = reports;
        this.liveMedia = liveMedia;
        this.caseOpener = caseOpener;
        this.notifier = notifier;
        this.publisher = publisher;
        this.clock = clock;
    }

    @Override
    public ReportFilingResponse file(ReportFilingRequest request) {
        ReservationFacts reservation = reservations.find(request.reservationId()).orElseThrow(() -> new ReservationUnknown("No reservation " + request.reservationId()));
        Report.Side side = Report.Side.valueOf(request.filedBy());
        String expected = side == Report.Side.CUSTOMER ? reservation.customerId() : reservation.providerId();
        if (!expected.equals(request.filerId())) {
            throw new NotInThisReservation(request.filerId() + " is not the " + side + " of reservation " + reservation.reservationId());
        }
        Report report = Report.file(UUID.randomUUID().toString(), reservation, side, Report.Category.valueOf(request.category()), request.description(),
                request.mediaIds(), liveMedia.areAllLive(request.mediaIds()), clock.instant());
        reports.save(report);
        SupportCase supportCase = caseOpener.open(SupportCase.Type.REPORT, reservation.reservationId(), report.id());
        notifier.otherSideToldOfReport(report);
        publisher.publish(new ReportOpenedIE(UUID.randomUUID(), clock.instant(), report.id(), report.reservationId(), side.name(), report.category().name()));
        return new ReportFilingResponse(report.id(), supportCase.id());
    }
}
