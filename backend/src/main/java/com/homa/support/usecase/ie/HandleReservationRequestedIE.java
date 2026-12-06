package com.homa.support.usecase.ie;

import com.homa.ie.events.ReservationRequestedIE;
import com.homa.support.domain.ReservationFacts;
import com.homa.support.usecase.port.in.ReservationRequestedIEHandler;
import com.homa.support.usecase.port.out.ReservationFactsRepository;

public final class HandleReservationRequestedIE implements ReservationRequestedIEHandler {

    private final ReservationFactsRepository reservations;

    public HandleReservationRequestedIE(ReservationFactsRepository reservations) {
        this.reservations = reservations;
    }

    @Override
    public void handle(ReservationRequestedIE event) {
        if (reservations.find(event.reservationId()).isEmpty()) {
            reservations.save(ReservationFacts.requested(event.reservationId(), event.customerId(), event.providerId(), event.jobTime(), event.protectionWindowEnd()));
        }
    }
}
