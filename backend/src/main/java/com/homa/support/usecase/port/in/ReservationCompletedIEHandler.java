package com.homa.support.usecase.port.in;

import com.homa.ie.events.ReservationCompletedIE;

/** Support learns of a reservation's completion media (SUP-4, RES-22). */
public interface ReservationCompletedIEHandler {

    void handle(ReservationCompletedIE event);
}
