package com.homa.chat.usecase.port.in;

import com.homa.ie.events.ReservationEndedIE;

/** A reservation ended before its job start: its chat is read-only at once (CHAT-5). */
public interface ReservationEndedIEHandler {

    void handle(ReservationEndedIE event);
}
