package com.homa.chat.usecase.ie;

import com.homa.chat.usecase.port.in.CustomerDeletedIEHandler;
import com.homa.chat.usecase.port.out.ChatRepository;
import com.homa.ie.events.CustomerDeletedIE;

public final class HandleCustomerDeletedIE implements CustomerDeletedIEHandler {

    private final ChatRepository chats;

    public HandleCustomerDeletedIE(ChatRepository chats) {
        this.chats = chats;
    }

    @Override
    public void handle(CustomerDeletedIE event) {
        chats.ofCustomer(event.customerId()).forEach(chat -> chats.save(chat.anonymise()));
    }
}
