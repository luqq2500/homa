package com.homa.chat.usecase.ie;

import com.homa.chat.usecase.port.in.ReportOpenedIEHandler;
import com.homa.chat.usecase.port.out.OpenReports;
import com.homa.ie.events.ReportOpenedIE;

/** Notes that a report is open about a reservation, so its chat is kept. */
public final class HandleReportOpenedIE implements ReportOpenedIEHandler {

    private final OpenReports openReports;

    public HandleReportOpenedIE(OpenReports openReports) {
        this.openReports = openReports;
    }

    @Override
    public void handle(ReportOpenedIE event) {
        openReports.opened(event.reportId(), event.reservationId());
    }
}
