package com.homa.customer.usecase;

import com.homa.customer.domain.Customer;
import com.homa.customer.usecase.dto.AccountDeletionRequest;
import com.homa.customer.usecase.dto.AccountDeletionResponse;
import com.homa.customer.usecase.exception.CustomerNotFound;
import com.homa.customer.usecase.port.in.MyAccountDeleter;
import com.homa.customer.usecase.port.out.CustomerIEPublisher;
import com.homa.customer.usecase.port.out.CustomerRepository;
import com.homa.ie.events.CustomerDeletionRequestedIE;
import java.time.Clock;
import java.util.UUID;

public final class DeleteMyAccount implements MyAccountDeleter {

    private final CustomerRepository customers;
    private final CustomerIEPublisher publisher;
    private final Clock clock;

    public DeleteMyAccount(CustomerRepository customers, CustomerIEPublisher publisher, Clock clock) {
        this.customers = customers;
        this.publisher = publisher;
        this.clock = clock;
    }

    @Override
    public AccountDeletionResponse delete(AccountDeletionRequest request) {
        Customer customer = customers.findById(request.customerId()).orElseThrow(() -> new CustomerNotFound("There is no customer " + request.customerId()));
        Customer pending = customer.requestDeletion();
        customers.save(pending);
        publisher.publish(new CustomerDeletionRequestedIE(UUID.randomUUID(), clock.instant(), pending.id()));
        return new AccountDeletionResponse(pending.status().name());
    }
}
