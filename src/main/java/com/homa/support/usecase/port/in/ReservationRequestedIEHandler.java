package com.homa.support.usecase.port.in;

import com.homa.ie.events.ReservationRequestedIE;

/** Learns the parties, the job time and the Protection Window of a new reservation (REPORT-1). */
public interface ReservationRequestedIEHandler {

    void handle(ReservationRequestedIE event);
}
