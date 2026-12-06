package com.homa.customer.usecase.port.in;

import com.homa.ie.events.CustomerReservationsClosedIE;

/** None of the customer's reservations is open any more: their account is erased, and payment records are kept (CUS-7). */
public interface CustomerReservationsClosedIEHandler {

    void handle(CustomerReservationsClosedIE event);
}
