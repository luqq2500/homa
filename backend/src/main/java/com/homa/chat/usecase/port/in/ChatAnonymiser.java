package com.homa.chat.usecase.port.in;

import com.homa.chat.usecase.dto.ChatAnonymisationRequest;
import com.homa.chat.usecase.dto.ChatAnonymisationResponse;

/** Clears reservation chats 12 months after their Protection Window, unless a report or case is open (Compliance list). Runs on a schedule. */
public interface ChatAnonymiser {

    ChatAnonymisationResponse anonymiseDue(ChatAnonymisationRequest request);
}
