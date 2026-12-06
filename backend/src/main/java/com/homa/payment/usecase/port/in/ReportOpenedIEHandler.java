package com.homa.payment.usecase.port.in;

import com.homa.ie.events.ReportOpenedIE;

/** A report is open: the reservation's payout waits (RES-23). */
public interface ReportOpenedIEHandler {

    void handle(ReportOpenedIE event);
}
