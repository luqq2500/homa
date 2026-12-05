package com.homa.reservation.usecase.ie;

import com.homa.ie.events.ReportOpenedIE;
import com.homa.reservation.domain.ReservationId;
import com.homa.reservation.usecase.port.in.ReportOpenedIEHandler;
import com.homa.reservation.usecase.port.out.OpenReports;

/** Notes that a report is open about a reservation, so its personal data is kept. */
public final class HandleReportOpenedIE implements ReportOpenedIEHandler {

    private final OpenReports openReports;

    public HandleReportOpenedIE(OpenReports openReports) {
        this.openReports = openReports;
    }

    @Override
    public void handle(ReportOpenedIE event) {
        openReports.opened(event.reportId(), new ReservationId(event.reservationId()));
    }
}
