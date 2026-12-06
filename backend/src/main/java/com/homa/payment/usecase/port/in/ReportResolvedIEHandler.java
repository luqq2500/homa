package com.homa.payment.usecase.port.in;

import com.homa.ie.events.ReportResolvedIE;

/** A report is resolved: the reservation's payout can be released once every report is (RES-23). */
public interface ReportResolvedIEHandler {

    void handle(ReportResolvedIE event);
}
