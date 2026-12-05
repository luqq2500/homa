package com.homa.chat.usecase.port.in;

import com.homa.chat.usecase.dto.ListChatsRequest;
import com.homa.chat.usecase.dto.ListChatsResponse;

/** A customer or a provider finds the chats they are in, such as the Enquiry a customer started (CHAT-1). */
public interface ChatLister {

    ListChatsResponse list(ListChatsRequest request);
}
