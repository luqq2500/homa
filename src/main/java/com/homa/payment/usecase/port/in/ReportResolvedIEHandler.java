package com.homa.payment.usecase.port.in;

import com.homa.ie.events.ReportResolvedIE;

/** A report was resolved: it no longer holds its reservation's payout back (PAID-2). */
public interface ReportResolvedIEHandler {

    void handle(ReportResolvedIE event);
}
