package com.homa.payment.usecase.port.in;

import com.homa.ie.events.ReservationCompletedIE;

/** Makes a payout wait for a job that was marked Completed. */
public interface ReservationCompletedIEHandler {

    void handle(ReservationCompletedIE event);
}
