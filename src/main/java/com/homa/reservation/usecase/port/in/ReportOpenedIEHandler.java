package com.homa.reservation.usecase.port.in;

import com.homa.ie.events.ReportOpenedIE;

/** A report was opened about a reservation: its personal data is kept until the report is resolved. */
public interface ReportOpenedIEHandler {

    void handle(ReportOpenedIE event);
}
