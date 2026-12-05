package com.homa.provider.usecase.port.in;

import com.homa.ie.events.ReservationRequestedIE;

/** A reservation was made for a provider: it is open. */
public interface ReservationRequestedIEHandler {

    void handle(ReservationRequestedIE event);
}
