package com.homa.chat.usecase;

import com.homa.chat.domain.Chat;
import com.homa.chat.usecase.dto.MessageSendRequest;
import com.homa.chat.usecase.dto.MessageSendResponse;
import com.homa.chat.usecase.port.in.MessageSender;
import com.homa.chat.usecase.port.out.ChatRepository;
import java.time.Clock;
import java.util.UUID;

public final class SendMessage implements MessageSender {

    private final ChatRepository chats;
    private final Clock clock;

    public SendMessage(ChatRepository chats, Clock clock) {
        this.chats = chats;
        this.clock = clock;
    }

    @Override
    public MessageSendResponse send(MessageSendRequest request) {
        Chat chat = Chats.load(chats, request.chatId());
        Chat.Sender role = Chats.roleOf(chat, request.senderId());
        if (role != Chat.Sender.valueOf(request.senderRole())) {
            throw new com.homa.chat.usecase.exception.NotInThisChat(request.senderId() + " is not the " + request.senderRole() + " of chat " + chat.id());
        }
        String messageId = UUID.randomUUID().toString();
        chats.save(chat.send(messageId, role, request.text(), request.mediaId(), clock.instant()));
        return new MessageSendResponse(messageId, Chat.OFF_PLATFORM_REMINDER);
    }
}
