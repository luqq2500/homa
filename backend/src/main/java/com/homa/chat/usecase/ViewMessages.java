package com.homa.chat.usecase;

import com.homa.chat.domain.Chat;
import com.homa.chat.usecase.dto.MessagesRequest;
import com.homa.chat.usecase.dto.MessagesResponse;
import com.homa.chat.usecase.port.in.MessagesViewer;
import com.homa.chat.usecase.port.out.ChatRepository;
import java.time.Clock;

public final class ViewMessages implements MessagesViewer {

    private final ChatRepository chats;
    private final Clock clock;

    public ViewMessages(ChatRepository chats, Clock clock) {
        this.chats = chats;
        this.clock = clock;
    }

    @Override
    public MessagesResponse view(MessagesRequest request) {
        Chat chat = Chats.load(chats, request.chatId());
        Chats.roleOf(chat, request.viewerId());
        return new MessagesResponse(
                chat.kind().name(),
                !chat.isOpen(clock.instant()),
                Chat.OFF_PLATFORM_REMINDER,
                chat.messages().stream()
                        .map(m -> new MessagesResponse.Message(m.id(), m.sender().name(), m.text(), m.mediaId(), m.sentAt()))
                        .toList());
    }
}
