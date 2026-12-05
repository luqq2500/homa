package com.homa.chat.usecase.port.in;

import com.homa.chat.usecase.dto.ReadChatEvidenceRequest;
import com.homa.chat.usecase.dto.ReadChatEvidenceResponse;

/** Support reads a reservation's chat as evidence for a report (CHAT-4). */
public interface ChatEvidenceReader {

    ReadChatEvidenceResponse read(ReadChatEvidenceRequest request);
}
