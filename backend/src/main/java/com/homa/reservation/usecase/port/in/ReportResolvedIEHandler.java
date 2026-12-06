package com.homa.reservation.usecase.port.in;

import com.homa.ie.events.ReportResolvedIE;

/** A resolved report applies its outcome: the refund or fee of a no-show (RPT-6, RPT-7, RPT-10). */
public interface ReportResolvedIEHandler {

    void handle(ReportResolvedIE event);
}
