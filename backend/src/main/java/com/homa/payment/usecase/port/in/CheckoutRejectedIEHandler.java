package com.homa.payment.usecase.port.in;

import com.homa.ie.events.CheckoutRejectedIE;

/** A confirmed payment no longer fits: it is refunded in full and the customer is told (RES-10). */
public interface CheckoutRejectedIEHandler {

    void handle(CheckoutRejectedIE event);
}
