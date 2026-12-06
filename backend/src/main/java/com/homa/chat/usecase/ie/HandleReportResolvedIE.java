package com.homa.chat.usecase.ie;

import com.homa.chat.usecase.port.in.ReportResolvedIEHandler;
import com.homa.chat.usecase.port.out.ChatRepository;
import com.homa.ie.events.ReportResolvedIE;

public final class HandleReportResolvedIE implements ReportResolvedIEHandler {

    private final ChatRepository chats;

    public HandleReportResolvedIE(ChatRepository chats) {
        this.chats = chats;
    }

    @Override
    public void handle(ReportResolvedIE event) {
        chats.findByReservation(event.reservationId()).ifPresent(chat -> chats.save(chat.reportResolved()));
    }
}
