package com.homa.payment.usecase.ie;

import com.homa.ie.events.ReportOpenedIE;
import com.homa.payment.usecase.port.in.ReportOpenedIEHandler;
import com.homa.payment.usecase.port.out.OpenReportCounts;

public final class HandleReportOpenedIE implements ReportOpenedIEHandler {

    private final OpenReportCounts openReports;

    public HandleReportOpenedIE(OpenReportCounts openReports) {
        this.openReports = openReports;
    }

    @Override
    public void handle(ReportOpenedIE event) {
        openReports.opened(event.reservationId());
    }
}
