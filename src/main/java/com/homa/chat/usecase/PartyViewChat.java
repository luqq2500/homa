package com.homa.chat.usecase;

import com.homa.chat.domain.Chat;
import com.homa.chat.domain.Message;
import com.homa.chat.usecase.dto.ViewChatRequest;
import com.homa.chat.usecase.dto.ViewChatResponse;
import com.homa.chat.usecase.port.in.ChatViewer;
import com.homa.chat.usecase.port.out.ChatRepository;
import com.homa.chat.usecase.port.out.CustomerDirectory;
import com.homa.chat.usecase.port.out.ProviderDirectory;
import java.time.Clock;
import java.util.List;

/** The customer or the provider of a chat reads it, including after it turned read-only (CHAT-3, CHAT-5). */
public final class PartyViewChat implements ChatViewer {

    private final ChatLookup lookup;
    private final Clock clock;

    public PartyViewChat(ChatRepository chats, CustomerDirectory customers, ProviderDirectory providers, Clock clock) {
        this.lookup = new ChatLookup(chats, customers, providers);
        this.clock = clock;
    }

    @Override
    public ViewChatResponse view(ViewChatRequest request) {
        Chat chat = lookup.of(request.account(), request.chatId()).chat();
        return new ViewChatResponse(
                chat.id().value(),
                chat.kind().name(),
                chat.reservationId().orElse(null),
                chat.customer().value(),
                chat.provider().value(),
                chat.isOpen(clock.instant()),
                chat.readOnlyFrom().orElse(null),
                lines(chat.messages()),
                Chat.OFF_PLATFORM_REMINDER);
    }

    private static List<ViewChatResponse.Line> lines(List<Message> messages) {
        return messages.stream()
                .map(message -> new ViewChatResponse.Line(
                        message.author().name(), message.text(), message.photo().orElse(null), message.sentAt()))
                .toList();
    }
}
