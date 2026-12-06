package com.homa.chat.usecase.ie;

import com.homa.chat.usecase.port.in.ReservationEndedIEHandler;
import com.homa.chat.usecase.port.out.ChatRepository;
import com.homa.ie.events.ReservationEndedIE;

/** A reservation that ends before its job start makes its chat read-only at once. Otherwise the chat stays open until the Protection Window ends (CHAT-5). */
public final class HandleReservationEndedIE implements ReservationEndedIEHandler {

    private final ChatRepository chats;

    public HandleReservationEndedIE(ChatRepository chats) {
        this.chats = chats;
    }

    @Override
    public void handle(ReservationEndedIE event) {
        if (event.endedBeforeJobStart()) {
            chats.findByReservation(event.reservationId()).ifPresent(chat -> chats.save(chat.reservationEndedBeforeJobStart()));
        }
    }
}
