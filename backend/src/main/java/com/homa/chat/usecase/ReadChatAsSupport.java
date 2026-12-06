package com.homa.chat.usecase;

import com.homa.chat.domain.Chat;
import com.homa.chat.usecase.dto.SupportChatReadRequest;
import com.homa.chat.usecase.dto.SupportChatReadResponse;
import com.homa.chat.usecase.exception.ChatNotFound;
import com.homa.chat.usecase.port.in.SupportChatReader;
import com.homa.chat.usecase.port.out.ChatRepository;

public final class ReadChatAsSupport implements SupportChatReader {

    private final ChatRepository chats;

    public ReadChatAsSupport(ChatRepository chats) {
        this.chats = chats;
    }

    @Override
    public SupportChatReadResponse read(SupportChatReadRequest request) {
        Chat chat = chats.findByReservation(request.reservationId()).orElseThrow(() -> new ChatNotFound("There is no chat for reservation " + request.reservationId()));
        return new SupportChatReadResponse(chat.messages().stream()
                .map(m -> new SupportChatReadResponse.Message(m.id(), m.sender().name(), m.text(), m.mediaId(), m.sentAt()))
                .toList());
    }
}
