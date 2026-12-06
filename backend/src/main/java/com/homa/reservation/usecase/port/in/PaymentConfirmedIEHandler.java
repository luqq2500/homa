package com.homa.reservation.usecase.port.in;

import com.homa.ie.events.PaymentConfirmedIE;

/** A confirmed payment creates a Requested reservation, if the helpers are still free and the customer has no overlapping reservation (RES-7, RES-9, RES-10). */
public interface PaymentConfirmedIEHandler {

    void handle(PaymentConfirmedIE event);
}
