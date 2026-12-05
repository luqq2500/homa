package com.homa.payment.usecase.port.in;

import com.homa.ie.events.ReportOpenedIE;

/** A report was opened about a reservation: its payout waits for the report to be resolved (PAID-2). */
public interface ReportOpenedIEHandler {

    void handle(ReportOpenedIE event);
}
