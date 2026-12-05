package com.homa.provider.usecase.ie;

import com.homa.ie.events.ReservationCompletedIE;
import com.homa.provider.domain.ProviderId;
import com.homa.provider.usecase.port.in.ReservationCompletedIEHandler;
import com.homa.provider.usecase.port.out.OpenReservationRepository;

/** A job was marked Completed: its reservation is no longer open. (SETUP-8). */
public final class HandleReservationCompletedIE implements ReservationCompletedIEHandler {

    private final OpenReservationRepository openReservations;

    public HandleReservationCompletedIE(OpenReservationRepository openReservations) {
        this.openReservations = openReservations;
    }

    @Override
    public void handle(ReservationCompletedIE event) {
        openReservations.closedOut(event.reservationId(), new ProviderId(event.providerId()));
    }
}
