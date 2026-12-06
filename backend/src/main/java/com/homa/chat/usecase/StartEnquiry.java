package com.homa.chat.usecase;

import com.homa.chat.domain.Chat;
import com.homa.chat.usecase.dto.EnquiryStartRequest;
import com.homa.chat.usecase.dto.EnquiryStartResponse;
import com.homa.chat.usecase.port.in.EnquiryStarter;
import com.homa.chat.usecase.port.out.ChatRepository;
import java.util.UUID;

public final class StartEnquiry implements EnquiryStarter {

    private final ChatRepository chats;

    public StartEnquiry(ChatRepository chats) {
        this.chats = chats;
    }

    @Override
    public EnquiryStartResponse start(EnquiryStartRequest request) {
        Chat enquiry = chats.findEnquiry(request.customerId(), request.providerId()).orElseGet(() -> {
            Chat started = Chat.startEnquiry(UUID.randomUUID().toString(), request.customerId(), request.providerId());
            chats.save(started);
            return started;
        });
        return new EnquiryStartResponse(enquiry.id(), Chat.OFF_PLATFORM_REMINDER);
    }
}
