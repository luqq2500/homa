package com.homa.chat.usecase;

import com.homa.chat.domain.Chat;
import com.homa.chat.usecase.exception.ChatNotFound;
import com.homa.chat.usecase.exception.NotInThisChat;
import com.homa.chat.usecase.port.out.ChatRepository;

/** What most use cases begin with: the chat they act on, and whether the person is in it. */
final class Chats {

    private Chats() {}

    static Chat load(ChatRepository chats, String chatId) {
        return chats.find(chatId).orElseThrow(() -> new ChatNotFound("There is no chat " + chatId));
    }

    static Chat.Sender roleOf(Chat chat, String senderId) {
        if (chat.customerId().equals(senderId)) {
            return Chat.Sender.CUSTOMER;
        }
        if (chat.providerId().equals(senderId)) {
            return Chat.Sender.PROVIDER;
        }
        throw new NotInThisChat(senderId + " is not in chat " + chat.id());
    }
}
