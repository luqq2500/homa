package com.homa.payment.usecase.port.in;

import com.homa.ie.events.ReservationCompletedIE;

/** A reservation is Completed: Payment creates its waiting payout (RES-23). */
public interface ReservationCompletedIEHandler {

    void handle(ReservationCompletedIE event);
}
