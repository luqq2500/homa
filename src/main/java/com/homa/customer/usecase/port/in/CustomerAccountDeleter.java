package com.homa.customer.usecase.port.in;

import com.homa.customer.usecase.dto.DeleteCustomerAccountRequest;

/** Support deletes a customer's account on their request (Compliance). */
public interface CustomerAccountDeleter {

    void delete(DeleteCustomerAccountRequest request);
}
