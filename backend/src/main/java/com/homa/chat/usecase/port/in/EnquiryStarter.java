package com.homa.chat.usecase.port.in;

import com.homa.chat.usecase.dto.EnquiryStartRequest;
import com.homa.chat.usecase.dto.EnquiryStartResponse;

/** A signed-in customer starts an Enquiry with a provider, or goes back to the one they have: it stays open (CHAT-1, CHAT-3). */
public interface EnquiryStarter {

    EnquiryStartResponse start(EnquiryStartRequest request);
}
