package com.homa.support.usecase.port.in;

import com.homa.ie.events.CustomerProfileChangedIE;

/** Support keeps the customer's details for cases (SUP-4). */
public interface CustomerProfileChangedIEHandler {

    void handle(CustomerProfileChangedIE event);
}
