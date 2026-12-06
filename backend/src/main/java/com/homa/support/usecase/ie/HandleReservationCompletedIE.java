package com.homa.support.usecase.ie;

import com.homa.ie.events.ReservationCompletedIE;
import com.homa.support.usecase.port.in.ReservationCompletedIEHandler;
import com.homa.support.usecase.port.out.ReservationFactsRepository;

public final class HandleReservationCompletedIE implements ReservationCompletedIEHandler {

    private final ReservationFactsRepository reservations;

    public HandleReservationCompletedIE(ReservationFactsRepository reservations) {
        this.reservations = reservations;
    }

    @Override
    public void handle(ReservationCompletedIE event) {
        reservations.find(event.reservationId()).ifPresent(r -> reservations.save(r.completed(event.completionMedia())));
    }
}
