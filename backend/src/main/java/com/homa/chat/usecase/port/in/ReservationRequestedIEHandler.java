package com.homa.chat.usecase.port.in;

import com.homa.ie.events.ReservationRequestedIE;

/** A reservation is Requested: its own chat opens (CHAT-1, CHAT-2). */
public interface ReservationRequestedIEHandler {

    void handle(ReservationRequestedIE event);
}
