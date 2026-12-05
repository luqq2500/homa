package com.homa.customer.usecase.port.in;

import com.homa.customer.usecase.dto.RegisterCustomerRequest;
import com.homa.customer.usecase.dto.RegisterCustomerResponse;

public interface CustomerRegistrar {

    RegisterCustomerResponse register(RegisterCustomerRequest request);
}
