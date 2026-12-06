package com.homa.reservation.usecase.port.in;

import com.homa.ie.events.ReportOpenedIE;

/** A report in the Protection Window is counted against the reservation (Compliance list). */
public interface ReportOpenedIEHandler {

    void handle(ReportOpenedIE event);
}
