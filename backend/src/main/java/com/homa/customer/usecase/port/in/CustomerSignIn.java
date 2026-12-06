package com.homa.customer.usecase.port.in;

import com.homa.customer.usecase.dto.CustomerSignInRequest;
import com.homa.customer.usecase.dto.CustomerSignInResponse;

/** A Google or Apple account signs in as a customer, if it holds one (CUS-2). */
public interface CustomerSignIn {

    CustomerSignInResponse signIn(CustomerSignInRequest request);
}
