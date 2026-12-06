package com.homa.customer.usecase;

import com.homa.customer.usecase.dto.MyDataRequest;
import com.homa.customer.usecase.dto.MyDataResponse;
import com.homa.customer.usecase.exception.CustomerNotFound;
import com.homa.customer.usecase.port.in.MyDataRequester;
import com.homa.customer.usecase.port.out.CustomerIEPublisher;
import com.homa.customer.usecase.port.out.CustomerRepository;
import com.homa.ie.events.CustomerDataRequestedIE;
import java.time.Clock;
import java.util.UUID;

public final class RequestMyData implements MyDataRequester {

    private final CustomerRepository customers;
    private final CustomerIEPublisher publisher;
    private final Clock clock;

    public RequestMyData(CustomerRepository customers, CustomerIEPublisher publisher, Clock clock) {
        this.customers = customers;
        this.publisher = publisher;
        this.clock = clock;
    }

    @Override
    public MyDataResponse request(MyDataRequest request) {
        customers.findById(request.customerId()).orElseThrow(() -> new CustomerNotFound("There is no customer " + request.customerId()));
        publisher.publish(new CustomerDataRequestedIE(UUID.randomUUID(), clock.instant(), request.customerId()));
        return new MyDataResponse(true);
    }
}
