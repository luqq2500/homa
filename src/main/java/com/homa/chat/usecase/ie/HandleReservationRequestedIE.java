package com.homa.chat.usecase.ie;

import com.homa.chat.domain.Chat;
import com.homa.chat.domain.ChatId;
import com.homa.chat.domain.CustomerId;
import com.homa.chat.domain.ProviderId;
import com.homa.chat.usecase.port.in.ReservationRequestedIEHandler;
import com.homa.chat.usecase.port.out.ChatRepository;
import com.homa.ie.events.ReservationRequestedIE;

/**
 * A reservation was Requested: it starts its own chat, open until its Protection Window ends. The Enquiry the customer
 * may have with the same provider is left as it is (CHAT-1, CHAT-2). Told twice, it opens the chat once.
 */
public final class HandleReservationRequestedIE implements ReservationRequestedIEHandler {

    private final ChatRepository chats;

    public HandleReservationRequestedIE(ChatRepository chats) {
        this.chats = chats;
    }

    @Override
    public void handle(ReservationRequestedIE event) {
        if (chats.find(new ChatId(event.reservationId())).isPresent()) {
            return;
        }
        chats.save(Chat.forReservation(
                event.reservationId(),
                new CustomerId(event.customerId()),
                new ProviderId(event.providerId()),
                event.protectionWindowEnd()));
    }
}
