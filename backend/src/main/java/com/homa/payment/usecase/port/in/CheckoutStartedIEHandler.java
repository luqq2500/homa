package com.homa.payment.usecase.port.in;

import com.homa.ie.events.CheckoutStartedIE;

/** A checkout was started: Payment records what is due and the platform fee shown at checkout (RES-6, RES-8, RES-24). */
public interface CheckoutStartedIEHandler {

    void handle(CheckoutStartedIE event);
}
