package com.homa.reservation.usecase.port.in;

import com.homa.ie.events.CustomerProfileChangedIE;

/** Keeps what Reservation knows of a customer's profile. */
public interface CustomerProfileChangedIEHandler {

    void handle(CustomerProfileChangedIE event);
}
