package com.homa.provider.usecase.port.in;

import com.homa.ie.events.ReservationEndedIE;

/** A reservation ended without being completed: it is no longer open. */
public interface ReservationEndedIEHandler {

    void handle(ReservationEndedIE event);
}
