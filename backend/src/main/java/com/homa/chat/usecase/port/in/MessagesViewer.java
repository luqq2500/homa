package com.homa.chat.usecase.port.in;

import com.homa.chat.usecase.dto.MessagesRequest;
import com.homa.chat.usecase.dto.MessagesResponse;

/** The customer or the provider reads their chat, including after it became read-only (CHAT-3, CHAT-5). */
public interface MessagesViewer {

    MessagesResponse view(MessagesRequest request);
}
