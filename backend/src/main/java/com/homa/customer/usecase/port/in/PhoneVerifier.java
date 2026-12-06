package com.homa.customer.usecase.port.in;

import com.homa.customer.usecase.dto.PhoneVerificationRequest;
import com.homa.customer.usecase.dto.PhoneVerificationResponse;

/** The customer enters the one-time code sent to their new phone number (CUS-3). */
public interface PhoneVerifier {

    PhoneVerificationResponse verify(PhoneVerificationRequest request);
}
