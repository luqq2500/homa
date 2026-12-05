package com.homa.payment.usecase.port.in;

import com.homa.ie.events.CheckoutRejectedIE;

/** Refunds a paid checkout that cannot become a reservation. */
public interface CheckoutRejectedIEHandler {

    void handle(CheckoutRejectedIE event);
}
