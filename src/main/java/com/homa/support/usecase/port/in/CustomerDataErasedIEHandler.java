package com.homa.support.usecase.port.in;

import com.homa.ie.events.CustomerDataErasedIE;

/** A customer's account was deleted: Support forgets their account and clears what its resolved reports say. */
public interface CustomerDataErasedIEHandler {

    void handle(CustomerDataErasedIE event);
}
