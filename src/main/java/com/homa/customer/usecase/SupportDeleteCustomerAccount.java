package com.homa.customer.usecase;

import com.homa.customer.domain.Customer;
import com.homa.customer.domain.CustomerId;
import com.homa.customer.usecase.dto.DeleteCustomerAccountRequest;
import com.homa.customer.usecase.exception.CustomerNotFound;
import com.homa.customer.usecase.port.in.CustomerAccountDeleter;
import com.homa.customer.usecase.port.out.CustomerIEPublisher;
import com.homa.customer.usecase.port.out.CustomerRepository;
import com.homa.ie.events.CustomerDataErasedIE;
import java.time.Clock;
import java.util.UUID;

/**
 * Support deletes a customer's account on their request. The customer's profile goes, and every other context is told to
 * delete or anonymise what it holds about them. Payment keeps its payment records (Compliance).
 */
public final class SupportDeleteCustomerAccount implements CustomerAccountDeleter {

    private final CustomerRepository customers;
    private final CustomerIEPublisher publisher;
    private final Clock clock;

    public SupportDeleteCustomerAccount(CustomerRepository customers, CustomerIEPublisher publisher, Clock clock) {
        this.customers = customers;
        this.publisher = publisher;
        this.clock = clock;
    }

    @Override
    public void delete(DeleteCustomerAccountRequest request) {
        Customer customer = customers.findById(new CustomerId(request.customerId()))
                .orElseThrow(() -> new CustomerNotFound("There is no customer " + request.customerId()));
        customers.delete(customer.id());
        publisher.publish(new CustomerDataErasedIE(
                UUID.randomUUID().toString(), clock.instant(), customer.id().value()));
    }
}
