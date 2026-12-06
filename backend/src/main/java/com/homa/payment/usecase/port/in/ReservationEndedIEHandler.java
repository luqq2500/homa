package com.homa.payment.usecase.port.in;

import com.homa.ie.events.ReservationEndedIE;

/** A reservation ended: Payment sends the refund at once (CNL-7) and owes the provider any fee (RES-25). */
public interface ReservationEndedIEHandler {

    void handle(ReservationEndedIE event);
}
