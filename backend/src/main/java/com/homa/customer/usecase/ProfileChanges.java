package com.homa.customer.usecase;

import com.homa.customer.domain.Customer;
import com.homa.customer.usecase.port.out.CustomerIEPublisher;
import com.homa.ie.events.CustomerProfileChangedIE;
import java.time.Clock;
import java.util.UUID;

/** Tells Reservation and Support what a customer's profile now says (RES-1, RES-8, RES-31, SUP-4). */
public final class ProfileChanges {

    private final CustomerIEPublisher publisher;
    private final Clock clock;

    public ProfileChanges(CustomerIEPublisher publisher, Clock clock) {
        this.publisher = publisher;
        this.clock = clock;
    }

    public void publish(Customer customer) {
        publisher.publish(new CustomerProfileChangedIE(
                UUID.randomUUID(),
                clock.instant(),
                customer.id(),
                customer.name(),
                customer.verifiedPhone(),
                customer.verifiedPhone() != null,
                customer.address(),
                customer.city(),
                customer.arrivalNote()));
    }
}
