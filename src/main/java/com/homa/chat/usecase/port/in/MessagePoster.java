package com.homa.chat.usecase.port.in;

import com.homa.chat.usecase.dto.PostMessageRequest;
import com.homa.chat.usecase.dto.PostMessageResponse;

/** The customer or the provider of a chat says something in it, while it is open (CHAT-2, CHAT-5). */
public interface MessagePoster {

    PostMessageResponse post(PostMessageRequest request);
}
