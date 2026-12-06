package com.homa.chat.usecase.port.in;

import com.homa.chat.usecase.dto.MyChatsRequest;
import com.homa.chat.usecase.dto.MyChatsResponse;

/** A customer's or a provider's chats. */
public interface MyChatsViewer {

    MyChatsResponse view(MyChatsRequest request);
}
