package com.homa.chat.usecase.port.in;

import com.homa.ie.events.ReservationRequestedIE;

/** Opens a reservation's own chat when it is Requested (CHAT-1, CHAT-2). */
public interface ReservationRequestedIEHandler {

    void handle(ReservationRequestedIE event);
}
