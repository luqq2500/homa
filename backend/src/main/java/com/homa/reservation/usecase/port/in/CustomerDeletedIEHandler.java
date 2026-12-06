package com.homa.reservation.usecase.port.in;

import com.homa.ie.events.CustomerDeletedIE;

/** The deleted customer's reservations are anonymised; the money stays (CUS-7, Compliance list). */
public interface CustomerDeletedIEHandler {

    void handle(CustomerDeletedIE event);
}
