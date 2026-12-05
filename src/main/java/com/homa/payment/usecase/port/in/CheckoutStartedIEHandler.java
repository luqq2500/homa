package com.homa.payment.usecase.port.in;

import com.homa.ie.events.CheckoutStartedIE;

/** Starts waiting for the payment of a checkout. */
public interface CheckoutStartedIEHandler {

    void handle(CheckoutStartedIE event);
}
