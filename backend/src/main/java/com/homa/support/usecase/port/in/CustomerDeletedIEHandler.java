package com.homa.support.usecase.port.in;

import com.homa.ie.events.CustomerDeletedIE;

/** The deleted customer's details are cleared from Support's view (CUS-7). */
public interface CustomerDeletedIEHandler {

    void handle(CustomerDeletedIE event);
}
