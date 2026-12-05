package com.homa.chat.usecase.port.in;

import com.homa.chat.usecase.dto.StartEnquiryRequest;
import com.homa.chat.usecase.dto.StartEnquiryResponse;

/** A customer asks a provider something before reserving (CHAT-1). */
public interface EnquiryStarter {

    StartEnquiryResponse start(StartEnquiryRequest request);
}
