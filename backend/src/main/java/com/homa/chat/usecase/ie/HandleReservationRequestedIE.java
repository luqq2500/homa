package com.homa.chat.usecase.ie;

import com.homa.chat.domain.Chat;
import com.homa.chat.usecase.port.in.ReservationRequestedIEHandler;
import com.homa.chat.usecase.port.out.ChatRepository;
import com.homa.ie.events.ReservationRequestedIE;
import java.util.UUID;

/** Each reservation starts its own chat; the Enquiry stays as it is (CHAT-1, CHAT-2). */
public final class HandleReservationRequestedIE implements ReservationRequestedIEHandler {

    private final ChatRepository chats;

    public HandleReservationRequestedIE(ChatRepository chats) {
        this.chats = chats;
    }

    @Override
    public void handle(ReservationRequestedIE event) {
        if (chats.findByReservation(event.reservationId()).isEmpty()) {
            chats.save(Chat.openForReservation(UUID.randomUUID().toString(), event.reservationId(), event.customerId(), event.providerId(), event.protectionWindowEnd()));
        }
    }
}
