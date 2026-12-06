package com.homa.chat.usecase;

import com.homa.chat.domain.Chat;
import com.homa.chat.domain.CustomerId;
import com.homa.chat.domain.Message;
import com.homa.chat.usecase.dto.ExportPersonalDataRequest;
import com.homa.chat.usecase.dto.ExportPersonalDataResponse;
import com.homa.chat.usecase.port.in.PersonalDataExporter;
import com.homa.chat.usecase.port.out.ChatRepository;
import com.homa.chat.usecase.port.out.MediaStore;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Support collects what Chat holds about a customer: their Enquiries and reservation chats, with every message. */
public final class SupportExportChatData implements PersonalDataExporter {

    private final ChatRepository chats;
    private final MediaStore media;

    public SupportExportChatData(ChatRepository chats, MediaStore media) {
        this.chats = chats;
        this.media = media;
    }

    @Override
    public ExportPersonalDataResponse export(ExportPersonalDataRequest request) {
        List<Map<String, Object>> held = new ArrayList<>();
        for (Chat chat : chats.findOfCustomer(new CustomerId(request.customerId()))) {
            held.add(describe(chat));
        }
        return new ExportPersonalDataResponse(Map.of("chats", held));
    }

    private Map<String, Object> describe(Chat chat) {
        Map<String, Object> described = new LinkedHashMap<>();
        described.put("chatId", chat.id().value());
        described.put("kind", chat.kind().name());
        described.put("providerId", chat.provider().value());
        described.put("reservationId", chat.reservationId().orElse(null));
        List<Map<String, Object>> messages = new ArrayList<>();
        for (Message message : chat.messages()) {
            Map<String, Object> said = new LinkedHashMap<>();
            said.put("author", message.author().name());
            said.put("text", message.text());
            said.put("photo", message.photo().map(media::viewUrl).orElse(null));
            said.put("sentAt", message.sentAt().toString());
            messages.add(said);
        }
        described.put("messages", messages);
        return described;
    }
}
