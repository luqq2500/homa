package com.homa.chat.usecase;

import com.homa.chat.domain.Chat;
import com.homa.chat.domain.ChatId;
import com.homa.chat.domain.ChatKind;
import com.homa.chat.domain.CustomerId;
import com.homa.chat.domain.ProviderId;
import com.homa.chat.usecase.port.out.ChatRepository;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Chats kept in memory. A chat is stored and read back as a copy, so a change that is not saved is not kept. */
final class InMemoryChats implements ChatRepository {

    private final Map<ChatId, Chat> stored = new LinkedHashMap<>();

    @Override
    public Optional<Chat> find(ChatId id) {
        return Optional.ofNullable(stored.get(id)).map(InMemoryChats::copy);
    }

    @Override
    public Optional<Chat> findEnquiry(CustomerId customer, ProviderId provider) {
        return stored.values().stream()
                .filter(chat -> chat.kind() == ChatKind.ENQUIRY)
                .filter(chat -> chat.customer().equals(customer) && chat.provider().equals(provider))
                .findFirst()
                .map(InMemoryChats::copy);
    }

    @Override
    public List<Chat> findOfCustomer(CustomerId customer) {
        return copies(chat -> chat.customer().equals(customer));
    }

    @Override
    public List<Chat> findOfProvider(ProviderId provider) {
        return copies(chat -> chat.provider().equals(provider));
    }

    @Override
    public List<Chat> findReservationChatsReadOnlyBy(java.time.Instant before) {
        return copies(chat -> chat.kind() == ChatKind.RESERVATION
                && chat.readOnlyFrom().filter(at -> !at.isAfter(before)).isPresent()
                && !chat.messages().isEmpty());
    }

    @Override
    public void save(Chat chat) {
        stored.put(chat.id(), copy(chat));
    }

    int count() {
        return stored.size();
    }

    private List<Chat> copies(java.util.function.Predicate<Chat> filter) {
        List<Chat> found = new ArrayList<>();
        stored.values().stream().filter(filter).map(InMemoryChats::copy).forEach(found::add);
        return found;
    }

    private static Chat copy(Chat chat) {
        return Chat.restore(
                chat.id(),
                chat.kind(),
                chat.customer(),
                chat.provider(),
                chat.reservationId().orElse(null),
                chat.readOnlyFrom().orElse(null),
                chat.messages(),
                chat.version());
    }
}
