package com.homa.chat.usecase.port.in;

import com.homa.chat.usecase.dto.MessageSendRequest;
import com.homa.chat.usecase.dto.MessageSendResponse;

/** The customer or the provider sends a message or a photo in a chat that is open (CHAT-2, CHAT-3, CHAT-5). */
public interface MessageSender {

    MessageSendResponse send(MessageSendRequest request);
}
