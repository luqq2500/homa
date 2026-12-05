package com.homa.reservation.usecase.port.in;

import com.homa.ie.events.NoShowConfirmedIE;

/** Support confirmed a no-show: the reservation ends, and the money outcome follows (REPORT-6 to REPORT-8). */
public interface NoShowConfirmedIEHandler {

    void handle(NoShowConfirmedIE event);
}
