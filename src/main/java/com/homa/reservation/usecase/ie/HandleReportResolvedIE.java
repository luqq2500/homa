package com.homa.reservation.usecase.ie;

import com.homa.ie.events.ReportResolvedIE;
import com.homa.reservation.usecase.port.in.ReportResolvedIEHandler;
import com.homa.reservation.usecase.port.out.OpenReports;

/** Notes that a report is resolved: its reservation may be anonymised when its time comes. */
public final class HandleReportResolvedIE implements ReportResolvedIEHandler {

    private final OpenReports openReports;

    public HandleReportResolvedIE(OpenReports openReports) {
        this.openReports = openReports;
    }

    @Override
    public void handle(ReportResolvedIE event) {
        openReports.resolved(event.reportId());
    }
}
