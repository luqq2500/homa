package com.homa.customer.usecase.port.in;

import com.homa.customer.usecase.dto.CustomerRegistrationRequest;
import com.homa.customer.usecase.dto.CustomerRegistrationResponse;

/** A customer registers with a name, a phone number, an address with its city and an arrival note, agreeing to the Terms of Service; a one-time code is sent to the phone (CUS-1, CUS-2, CUS-3). */
public interface CustomerRegistrator {

    CustomerRegistrationResponse register(CustomerRegistrationRequest request);
}
