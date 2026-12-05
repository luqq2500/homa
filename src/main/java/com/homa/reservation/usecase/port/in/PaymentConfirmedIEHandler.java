package com.homa.reservation.usecase.port.in;

import com.homa.ie.events.PaymentConfirmedIE;

/** Turns a paid checkout into a reservation, or rejects it. */
public interface PaymentConfirmedIEHandler {

    void handle(PaymentConfirmedIE event);
}
