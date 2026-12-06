package com.homa.reservation.usecase.ie;

import com.homa.ie.events.ReportOpenedIE;
import com.homa.reservation.usecase.port.in.ReportOpenedIEHandler;
import com.homa.reservation.usecase.port.out.ReservationRepository;

public final class HandleReportOpenedIE implements ReportOpenedIEHandler {

    private final ReservationRepository reservations;

    public HandleReportOpenedIE(ReservationRepository reservations) {
        this.reservations = reservations;
    }

    @Override
    public void handle(ReportOpenedIE event) {
        reservations.find(event.reservationId()).ifPresent(r -> reservations.save(r.reportOpened()));
    }
}
