package com.homa.chat.usecase.port.in;

import com.homa.ie.events.CustomerDataErasedIE;

/** A customer's account was deleted: their chats stop holding what was said. */
public interface CustomerDataErasedIEHandler {

    void handle(CustomerDataErasedIE event);
}
