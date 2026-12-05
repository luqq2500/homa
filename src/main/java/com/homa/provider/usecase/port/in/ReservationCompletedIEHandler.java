package com.homa.provider.usecase.port.in;

import com.homa.ie.events.ReservationCompletedIE;

/** A job was marked Completed: its reservation is no longer open. */
public interface ReservationCompletedIEHandler {

    void handle(ReservationCompletedIE event);
}
