package com.homa.reservation.usecase.port.in;

import com.homa.ie.events.ReportResolvedIE;

/** A report about a reservation was resolved. */
public interface ReportResolvedIEHandler {

    void handle(ReportResolvedIE event);
}
