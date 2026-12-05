package com.homa.chat.usecase.port.in;

import com.homa.ie.events.ReservationEndedIE;

/** Closes a reservation's chat at once when the reservation ends before its job start (CHAT-5). */
public interface ReservationEndedIEHandler {

    void handle(ReservationEndedIE event);
}
