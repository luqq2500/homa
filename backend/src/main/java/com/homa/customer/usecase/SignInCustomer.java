package com.homa.customer.usecase;

import com.homa.customer.domain.Customer;
import com.homa.customer.usecase.dto.CustomerSignInRequest;
import com.homa.customer.usecase.dto.CustomerSignInResponse;
import com.homa.customer.usecase.port.in.CustomerSignIn;
import com.homa.customer.usecase.port.out.CustomerRepository;

public final class SignInCustomer implements CustomerSignIn {

    private final CustomerRepository customers;

    public SignInCustomer(CustomerRepository customers) {
        this.customers = customers;
    }

    @Override
    public CustomerSignInResponse signIn(CustomerSignInRequest request) {
        return customers
                .findBySubject(request.subject())
                .map(Customer::id)
                .map(id -> new CustomerSignInResponse(true, id))
                .orElseGet(() -> new CustomerSignInResponse(false, null));
    }
}
