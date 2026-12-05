package com.homa.feedback.usecase.port.in;

import com.homa.ie.events.ReservationCompletedIE;

/** Feedback learns that a reservation is Completed, which is when its parties can rate Homa (RATE-1). */
public interface ReservationCompletedIEHandler {

    void handle(ReservationCompletedIE event);
}
