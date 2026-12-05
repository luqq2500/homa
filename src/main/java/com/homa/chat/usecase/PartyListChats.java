package com.homa.chat.usecase;

import com.homa.chat.domain.Chat;
import com.homa.chat.domain.Message;
import com.homa.chat.usecase.dto.ListChatsRequest;
import com.homa.chat.usecase.dto.ListChatsResponse;
import com.homa.chat.usecase.port.in.ChatLister;
import com.homa.chat.usecase.port.out.ChatRepository;
import com.homa.chat.usecase.port.out.CustomerDirectory;
import com.homa.chat.usecase.port.out.ProviderDirectory;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** A person finds their chats: the ones they started as a customer and the ones asked of them as a provider (CHAT-1). */
public final class PartyListChats implements ChatLister {

    private static final Comparator<Chat> LATEST_FIRST =
            Comparator.comparing(PartyListChats::lastMessageAt, Comparator.nullsLast(Comparator.reverseOrder()));

    private final ChatRepository chats;
    private final CustomerDirectory customers;
    private final ProviderDirectory providers;
    private final Clock clock;

    public PartyListChats(
            ChatRepository chats, CustomerDirectory customers, ProviderDirectory providers, Clock clock) {
        this.chats = chats;
        this.customers = customers;
        this.providers = providers;
        this.clock = clock;
    }

    @Override
    public ListChatsResponse list(ListChatsRequest request) {
        List<Chat> mine = new ArrayList<>();
        customers.findByAccount(request.account()).ifPresent(customer -> mine.addAll(chats.findOfCustomer(customer)));
        providers.findByAccount(request.account())
                .ifPresent(provider -> mine.addAll(chats.findOfProvider(provider.id())));
        Instant now = clock.instant();
        return new ListChatsResponse(
                mine.stream()
                        .sorted(LATEST_FIRST)
                        .map(chat -> new ListChatsResponse.Entry(
                                chat.id().value(),
                                chat.kind().name(),
                                chat.reservationId().orElse(null),
                                chat.isOpen(now),
                                lastMessageAt(chat)))
                        .toList(),
                Chat.OFF_PLATFORM_REMINDER);
    }

    private static Instant lastMessageAt(Chat chat) {
        List<Message> messages = chat.messages();
        return messages.isEmpty() ? null : messages.get(messages.size() - 1).sentAt();
    }
}
