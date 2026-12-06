package com.homa.support.usecase.port.in;

import com.homa.ie.events.ReservationRequestedIE;

/** Support learns of a reservation: who, when, and its Protection Window (RPT-1). */
public interface ReservationRequestedIEHandler {

    void handle(ReservationRequestedIE event);
}
