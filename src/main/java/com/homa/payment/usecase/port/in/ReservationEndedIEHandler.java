package com.homa.payment.usecase.port.in;

import com.homa.ie.events.ReservationEndedIE;

/** Refunds the customer when a reservation ends. */
public interface ReservationEndedIEHandler {

    void handle(ReservationEndedIE event);
}
