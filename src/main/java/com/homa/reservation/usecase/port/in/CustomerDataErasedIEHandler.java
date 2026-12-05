package com.homa.reservation.usecase.port.in;

import com.homa.ie.events.CustomerDataErasedIE;

/** A customer's account was deleted: Reservation forgets the address on their profile and clears their ended reservations. */
public interface CustomerDataErasedIEHandler {

    void handle(CustomerDataErasedIE event);
}
