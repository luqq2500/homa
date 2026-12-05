package com.homa.chat.usecase.port.in;

import com.homa.chat.usecase.dto.ViewChatRequest;
import com.homa.chat.usecase.dto.ViewChatResponse;

/** The customer or the provider of a chat reads it, open or read-only (CHAT-3, CHAT-5). */
public interface ChatViewer {

    ViewChatResponse view(ViewChatRequest request);
}
