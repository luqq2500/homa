package com.homa.chat.usecase.port.in;

import com.homa.ie.events.CustomerProfileChangedIE;

/** Learns which account a customer signs in with, so Chat can tell who is speaking. */
public interface CustomerProfileChangedIEHandler {

    void handle(CustomerProfileChangedIE event);
}
