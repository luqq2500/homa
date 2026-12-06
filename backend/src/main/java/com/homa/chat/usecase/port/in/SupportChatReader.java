package com.homa.chat.usecase.port.in;

import com.homa.chat.usecase.dto.SupportChatReadRequest;
import com.homa.chat.usecase.dto.SupportChatReadResponse;

/** Support reads a reservation's chat as evidence for a report (CHAT-4). Only a Support user can reach it (SUP-1). */
public interface SupportChatReader {

    SupportChatReadResponse read(SupportChatReadRequest request);
}
