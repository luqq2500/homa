package com.homa.chat.usecase;

import com.homa.chat.domain.Chat;
import com.homa.chat.domain.ChatId;
import com.homa.chat.domain.Party;
import com.homa.chat.usecase.exception.ChatNotFound;
import com.homa.chat.usecase.port.out.ChatRepository;
import com.homa.chat.usecase.port.out.CustomerDirectory;
import com.homa.chat.usecase.port.out.ProviderDirectory;

/**
 * Finds a chat for the person who signed in, and only if they are its customer or its provider. A chat that is someone
 * else's reads as not found.
 */
final class ChatLookup {

    /** A chat, and which side the person who asked speaks for in it. */
    record Participation(Chat chat, Party party) {}

    private final ChatRepository chats;
    private final CustomerDirectory customers;
    private final ProviderDirectory providers;

    ChatLookup(ChatRepository chats, CustomerDirectory customers, ProviderDirectory providers) {
        this.chats = chats;
        this.customers = customers;
        this.providers = providers;
    }

    Participation of(String account, String chatId) {
        Chat chat = chats.find(new ChatId(chatId)).orElseThrow(() -> notFound(chatId));
        Party party = chat.partyOf(customers.findByAccount(account), providers.findByAccount(account).map(ProviderDirectory.Entry::id))
                .orElseThrow(() -> notFound(chatId));
        return new Participation(chat, party);
    }

    private static ChatNotFound notFound(String chatId) {
        return new ChatNotFound("There is no chat " + chatId + " for you");
    }
}
