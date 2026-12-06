package com.homa.chat.usecase;

import com.homa.chat.domain.Chat;
import com.homa.chat.usecase.dto.MyChatsRequest;
import com.homa.chat.usecase.dto.MyChatsResponse;
import com.homa.chat.usecase.port.in.MyChatsViewer;
import com.homa.chat.usecase.port.out.ChatRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;

public final class ViewMyChats implements MyChatsViewer {

    private final ChatRepository chats;
    private final Clock clock;

    public ViewMyChats(ChatRepository chats, Clock clock) {
        this.chats = chats;
        this.clock = clock;
    }

    @Override
    public MyChatsResponse view(MyChatsRequest request) {
        Instant now = clock.instant();
        List<Chat> mine = Chat.Sender.valueOf(request.role()) == Chat.Sender.CUSTOMER ? chats.ofCustomer(request.viewerId()) : chats.ofProvider(request.viewerId());
        return new MyChatsResponse(mine.stream()
                .map(c -> new MyChatsResponse.Chat(c.id(), c.kind().name(), c.reservationId(), c.customerId(), c.providerId(), !c.isOpen(now)))
                .toList());
    }
}
