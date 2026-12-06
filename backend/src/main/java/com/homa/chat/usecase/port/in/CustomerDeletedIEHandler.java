package com.homa.chat.usecase.port.in;

import com.homa.ie.events.CustomerDeletedIE;

/** The deleted customer's chats are cleared (CUS-7, Compliance list). */
public interface CustomerDeletedIEHandler {

    void handle(CustomerDeletedIE event);
}
