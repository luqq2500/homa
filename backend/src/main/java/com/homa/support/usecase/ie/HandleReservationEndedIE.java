package com.homa.support.usecase.ie;

import com.homa.ie.events.ReservationEndedIE;
import com.homa.support.usecase.port.in.ReservationEndedIEHandler;
import com.homa.support.usecase.port.out.ReservationFactsRepository;

public final class HandleReservationEndedIE implements ReservationEndedIEHandler {

    private final ReservationFactsRepository reservations;

    public HandleReservationEndedIE(ReservationFactsRepository reservations) {
        this.reservations = reservations;
    }

    @Override
    public void handle(ReservationEndedIE event) {
        reservations.find(event.reservationId())
                .ifPresent(r -> reservations.save(r.ended(event.status(), event.cause(), event.refundToCustomer(), event.earnedByProvider())));
    }
}
