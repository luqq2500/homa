package com.homa.support.usecase.port.in;

import com.homa.ie.events.ReservationEndedIE;

/** Learns that a reservation ended, and counts a provider's cancellation (REPORT-1, REPORT-10, HANDLE-2). */
public interface ReservationEndedIEHandler {

    void handle(ReservationEndedIE event);
}
