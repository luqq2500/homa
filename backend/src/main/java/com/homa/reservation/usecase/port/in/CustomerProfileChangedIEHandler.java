package com.homa.reservation.usecase.port.in;

import com.homa.ie.events.CustomerProfileChangedIE;

/** Reservation's read model of the customer follows their profile; reservations already made keep what they were made with (CUS-5, RES-8). */
public interface CustomerProfileChangedIEHandler {

    void handle(CustomerProfileChangedIE event);
}
