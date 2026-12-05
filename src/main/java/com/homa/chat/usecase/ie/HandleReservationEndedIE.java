package com.homa.chat.usecase.ie;

import com.homa.chat.domain.Chat;
import com.homa.chat.domain.ChatId;
import com.homa.chat.usecase.exception.ChatNotFound;
import com.homa.chat.usecase.port.in.ReservationEndedIEHandler;
import com.homa.chat.usecase.port.out.ChatRepository;
import com.homa.ie.events.ReservationEndedIE;

/**
 * A reservation ended without being completed. If that was before its job start, its chat is read-only at once;
 * otherwise it stays open until the Protection Window ends (CHAT-5). A reservation whose chat is not opened yet is not
 * handled, so the event is delivered again.
 */
public final class HandleReservationEndedIE implements ReservationEndedIEHandler {

    private final ChatRepository chats;

    public HandleReservationEndedIE(ChatRepository chats) {
        this.chats = chats;
    }

    @Override
    public void handle(ReservationEndedIE event) {
        Chat chat = chats.find(new ChatId(event.reservationId()))
                .orElseThrow(() -> new ChatNotFound("The chat of reservation " + event.reservationId() + " is not opened yet"));
        chat.reservationEnded(event.endedBeforeStart(), event.occurredAt());
        chats.save(chat);
    }
}
