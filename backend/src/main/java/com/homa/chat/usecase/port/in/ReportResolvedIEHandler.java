package com.homa.chat.usecase.port.in;

import com.homa.ie.events.ReportResolvedIE;

/** A report is resolved (Compliance list). */
public interface ReportResolvedIEHandler {

    void handle(ReportResolvedIE event);
}
