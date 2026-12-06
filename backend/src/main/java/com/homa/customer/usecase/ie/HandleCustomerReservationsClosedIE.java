package com.homa.customer.usecase.ie;

import com.homa.customer.domain.Customer;
import com.homa.customer.usecase.port.in.CustomerReservationsClosedIEHandler;
import com.homa.customer.usecase.port.out.CustomerIEPublisher;
import com.homa.customer.usecase.port.out.CustomerMediaStore;
import com.homa.customer.usecase.port.out.CustomerRepository;
import com.homa.ie.events.CustomerDeletedIE;
import com.homa.ie.events.CustomerReservationsClosedIE;
import java.time.Clock;
import java.util.UUID;

public final class HandleCustomerReservationsClosedIE implements CustomerReservationsClosedIEHandler {

    private final CustomerRepository customers;
    private final CustomerMediaStore media;
    private final CustomerIEPublisher publisher;
    private final Clock clock;

    public HandleCustomerReservationsClosedIE(CustomerRepository customers, CustomerMediaStore media, CustomerIEPublisher publisher, Clock clock) {
        this.customers = customers;
        this.media = media;
        this.publisher = publisher;
        this.clock = clock;
    }

    @Override
    public void handle(CustomerReservationsClosedIE event) {
        customers.findById(event.customerId()).ifPresent(customer -> {
            String photo = customer.photo();
            Customer erased = customer.reservationsClosed().erase();
            customers.save(erased);
            if (photo != null) {
                media.delete(photo);
            }
            publisher.publish(new CustomerDeletedIE(UUID.randomUUID(), clock.instant(), erased.id()));
        });
    }
}
