package com.homa.support.usecase.port.in;

import com.homa.ie.events.CustomerDataRequestedIE;

/** A customer requested their data in the app: a case opens and is emailed to Support (CUS-6, SUP-2). */
public interface CustomerDataRequestedIEHandler {

    void handle(CustomerDataRequestedIE event);
}
