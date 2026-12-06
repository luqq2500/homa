package com.homa.chat.usecase.ie;

import com.homa.chat.usecase.port.in.ReportOpenedIEHandler;
import com.homa.chat.usecase.port.out.ChatRepository;
import com.homa.ie.events.ReportOpenedIE;

public final class HandleReportOpenedIE implements ReportOpenedIEHandler {

    private final ChatRepository chats;

    public HandleReportOpenedIE(ChatRepository chats) {
        this.chats = chats;
    }

    @Override
    public void handle(ReportOpenedIE event) {
        chats.findByReservation(event.reservationId()).ifPresent(chat -> chats.save(chat.reportOpened()));
    }
}
