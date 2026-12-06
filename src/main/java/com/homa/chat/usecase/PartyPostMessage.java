package com.homa.chat.usecase;

import com.homa.chat.domain.Message;
import com.homa.chat.usecase.dto.PostMessageRequest;
import com.homa.chat.usecase.dto.PostMessageResponse;
import com.homa.chat.usecase.exception.PhotoNotUploaded;
import com.homa.chat.usecase.port.in.MessagePoster;
import com.homa.chat.usecase.port.out.ChatRepository;
import com.homa.chat.usecase.port.out.CustomerDirectory;
import com.homa.chat.usecase.port.out.MediaStore;
import com.homa.chat.usecase.port.out.ProviderDirectory;
import com.homa.chat.domain.Chat;
import java.time.Clock;
import java.util.Optional;

/** The customer or the provider of a chat says something in it. The chat decides whether it still takes messages (CHAT-2, CHAT-5). */
public final class PartyPostMessage implements MessagePoster {

    private final ChatLookup lookup;
    private final ChatRepository chats;
    private final MediaStore media;
    private final Clock clock;

    public PartyPostMessage(
            ChatRepository chats,
            CustomerDirectory customers,
            ProviderDirectory providers,
            MediaStore media,
            Clock clock) {
        this.lookup = new ChatLookup(chats, customers, providers);
        this.chats = chats;
        this.media = media;
        this.clock = clock;
    }

    @Override
    public PostMessageResponse post(PostMessageRequest request) {
        ChatLookup.Participation participation = lookup.of(request.account(), request.chatId());
        Chat chat = participation.chat();
        Message message = chat.post(participation.party(), request.text(), Optional.ofNullable(request.photo()), clock.instant());
        message.photo().ifPresent(photo -> {
            if (!media.holds(chat.id().value(), photo)) {
                throw new PhotoNotUploaded("Upload the photo for this chat before sending it in a message");
            }
        });
        chats.save(chat);
        return new PostMessageResponse(
                chat.id().value(),
                message.author().name(),
                message.text(),
                message.photo().map(media::viewUrl).orElse(null),
                message.sentAt(),
                Chat.OFF_PLATFORM_REMINDER);
    }
}
