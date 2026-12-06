package com.homa.payment.usecase.ie;

import com.homa.ie.events.ReportResolvedIE;
import com.homa.payment.usecase.port.in.ReportResolvedIEHandler;
import com.homa.payment.usecase.port.out.OpenReportCounts;

public final class HandleReportResolvedIE implements ReportResolvedIEHandler {

    private final OpenReportCounts openReports;

    public HandleReportResolvedIE(OpenReportCounts openReports) {
        this.openReports = openReports;
    }

    @Override
    public void handle(ReportResolvedIE event) {
        openReports.resolved(event.reservationId());
    }
}
