package com.homa.provider.usecase.ie;

import com.homa.ie.events.ReservationEndedIE;
import com.homa.provider.domain.ProviderId;
import com.homa.provider.usecase.port.in.ReservationEndedIEHandler;
import com.homa.provider.usecase.port.out.OpenReservationRepository;

/** A reservation ended without being completed: it is no longer open. (SETUP-8). */
public final class HandleReservationEndedIE implements ReservationEndedIEHandler {

    private final OpenReservationRepository openReservations;

    public HandleReservationEndedIE(OpenReservationRepository openReservations) {
        this.openReservations = openReservations;
    }

    @Override
    public void handle(ReservationEndedIE event) {
        openReservations.closedOut(event.reservationId(), new ProviderId(event.providerId()));
    }
}
