package com.homa.chat.usecase;

import com.homa.chat.usecase.dto.RequestChatPhotoUploadRequest;
import com.homa.chat.usecase.dto.RequestChatPhotoUploadResponse;
import com.homa.chat.usecase.port.in.ChatPhotoUploader;
import com.homa.chat.usecase.port.out.ChatRepository;
import com.homa.chat.usecase.port.out.CustomerDirectory;
import com.homa.chat.usecase.port.out.MediaStore;
import com.homa.chat.usecase.port.out.ProviderDirectory;

/**
 * The customer or the provider of a chat is given a place to upload the photo of a message, because a photo goes
 * straight to storage and never through the app (CHAT-1). A chat that is someone else's reads as not found.
 */
public final class PartyRequestChatPhotoUpload implements ChatPhotoUploader {

    private final ChatLookup lookup;
    private final MediaStore media;

    public PartyRequestChatPhotoUpload(
            ChatRepository chats, CustomerDirectory customers, ProviderDirectory providers, MediaStore media) {
        this.lookup = new ChatLookup(chats, customers, providers);
        this.media = media;
    }

    @Override
    public RequestChatPhotoUploadResponse requestUpload(RequestChatPhotoUploadRequest request) {
        String chatId = lookup.of(request.account(), request.chatId()).chat().id().value();
        MediaStore.Slot slot = media.slot(chatId, request.contentType(), request.sizeBytes());
        return new RequestChatPhotoUploadResponse(slot.key(), slot.url(), slot.contentType(), slot.expiresAt());
    }
}
