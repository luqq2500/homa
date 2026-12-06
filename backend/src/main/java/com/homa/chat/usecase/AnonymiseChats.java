package com.homa.chat.usecase;

import com.homa.chat.domain.Chat;
import com.homa.chat.usecase.dto.ChatAnonymisationRequest;
import com.homa.chat.usecase.dto.ChatAnonymisationResponse;
import com.homa.chat.usecase.port.in.ChatAnonymiser;
import com.homa.chat.usecase.port.out.ChatRepository;
import com.homa.kernel.MalaysiaTime;
import java.time.Clock;
import java.time.Instant;

public final class AnonymiseChats implements ChatAnonymiser {

    private final ChatRepository chats;
    private final Clock clock;

    public AnonymiseChats(ChatRepository chats, Clock clock) {
        this.chats = chats;
        this.clock = clock;
    }

    /** 12 months after the Protection Window ends; a chat with an open report or case is kept as it is. */
    @Override
    public ChatAnonymisationResponse anonymiseDue(ChatAnonymisationRequest request) {
        Instant cutoff = clock.instant().atZone(MalaysiaTime.ZONE).minusMonths(12).toInstant();
        int anonymised = 0;
        for (Chat chat : chats.reservationChatsWithWindowOverBy(cutoff)) {
            if (chat.openReports() == 0) {
                chats.save(chat.anonymise());
                anonymised++;
            }
        }
        return new ChatAnonymisationResponse(anonymised);
    }
}
