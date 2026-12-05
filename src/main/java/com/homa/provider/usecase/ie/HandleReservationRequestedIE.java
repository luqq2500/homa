package com.homa.provider.usecase.ie;

import com.homa.ie.events.ReservationRequestedIE;
import com.homa.provider.domain.ProviderId;
import com.homa.provider.usecase.port.in.ReservationRequestedIEHandler;
import com.homa.provider.usecase.port.out.OpenReservationRepository;

/** A reservation was made for a provider: it is open. (SETUP-8). */
public final class HandleReservationRequestedIE implements ReservationRequestedIEHandler {

    private final OpenReservationRepository openReservations;

    public HandleReservationRequestedIE(OpenReservationRepository openReservations) {
        this.openReservations = openReservations;
    }

    @Override
    public void handle(ReservationRequestedIE event) {
        openReservations.opened(event.reservationId(), new ProviderId(event.providerId()));
    }
}
