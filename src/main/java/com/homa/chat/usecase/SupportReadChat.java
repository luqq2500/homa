package com.homa.chat.usecase;

import com.homa.chat.domain.Chat;
import com.homa.chat.domain.ChatId;
import com.homa.chat.domain.Message;
import com.homa.chat.usecase.dto.ReadChatEvidenceRequest;
import com.homa.chat.usecase.dto.ReadChatEvidenceResponse;
import com.homa.chat.usecase.exception.ChatNotFound;
import com.homa.chat.usecase.port.in.ChatEvidenceReader;
import com.homa.chat.usecase.port.out.ChatRepository;
import com.homa.chat.usecase.port.out.MediaStore;
import java.time.Clock;
import java.util.List;

/**
 * Support reads a reservation's chat as evidence for a report, open or read-only. Who counts as Support is decided where
 * the request enters (CHAT-4).
 */
public final class SupportReadChat implements ChatEvidenceReader {

    private final ChatRepository chats;
    private final MediaStore media;
    private final Clock clock;

    public SupportReadChat(ChatRepository chats, MediaStore media, Clock clock) {
        this.chats = chats;
        this.media = media;
        this.clock = clock;
    }

    @Override
    public ReadChatEvidenceResponse read(ReadChatEvidenceRequest request) {
        Chat chat = chats.find(new ChatId(request.reservationId()))
                .filter(found -> found.reservationId().isPresent())
                .orElseThrow(() -> new ChatNotFound("There is no chat for reservation " + request.reservationId()));
        return new ReadChatEvidenceResponse(
                chat.id().value(),
                request.reservationId(),
                chat.customer().value(),
                chat.provider().value(),
                chat.isOpen(clock.instant()),
                lines(chat.messages()),
                Chat.OFF_PLATFORM_REMINDER);
    }

    private List<ReadChatEvidenceResponse.Line> lines(List<Message> messages) {
        return messages.stream()
                .map(message -> new ReadChatEvidenceResponse.Line(
                        message.author().name(), message.text(), message.photo().map(media::viewUrl).orElse(null), message.sentAt()))
                .toList();
    }
}
