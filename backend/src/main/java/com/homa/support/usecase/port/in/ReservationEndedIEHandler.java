package com.homa.support.usecase.port.in;

import com.homa.ie.events.ReservationEndedIE;

/** Support learns how a reservation ended and what it refunded and earned (SUP-4). */
public interface ReservationEndedIEHandler {

    void handle(ReservationEndedIE event);
}
