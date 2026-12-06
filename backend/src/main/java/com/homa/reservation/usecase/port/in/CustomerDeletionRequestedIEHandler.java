package com.homa.reservation.usecase.port.in;

import com.homa.ie.events.CustomerDeletionRequestedIE;

/** Every reservation of the customer that hasn't ended is withdrawn or cancelled, under CNL-2 and CNL-4 to CNL-6 (CUS-7). */
public interface CustomerDeletionRequestedIEHandler {

    void handle(CustomerDeletionRequestedIE event);
}
