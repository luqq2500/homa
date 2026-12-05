package com.homa.chat.usecase.ie;

import com.homa.chat.usecase.port.in.ReportResolvedIEHandler;
import com.homa.chat.usecase.port.out.OpenReports;
import com.homa.ie.events.ReportResolvedIE;

/** Notes that a report is resolved: its reservation's chat may be cleared when its time comes. */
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
