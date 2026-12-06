package com.homa.rating.usecase.port.in;

import com.homa.ie.events.ReservationCompletedIE;

/** A reservation is Completed: both sides are asked to rate Homa (RATE-1). */
public interface ReservationCompletedIEHandler {

    void handle(ReservationCompletedIE event);
}
