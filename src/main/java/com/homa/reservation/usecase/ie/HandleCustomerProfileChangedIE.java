package com.homa.reservation.usecase.ie;

import com.homa.ie.events.CustomerProfileChangedIE;
import com.homa.reservation.domain.CustomerId;
import com.homa.reservation.domain.CustomerProfile;
import com.homa.reservation.domain.HomeAddress;
import com.homa.reservation.usecase.port.in.CustomerProfileChangedIEHandler;
import com.homa.reservation.usecase.port.out.CustomerProfileRepository;

/**
 * Keeps the customer's address and arrival note as the Customer context last announced them (RES-1). A checkout copies
 * them when it starts, so a later change never touches a reservation that exists (RES-9). An announcement older than the
 * one in use is ignored.
 */
public final class HandleCustomerProfileChangedIE implements CustomerProfileChangedIEHandler {

    private final CustomerProfileRepository customers;

    public HandleCustomerProfileChangedIE(CustomerProfileRepository customers) {
        this.customers = customers;
    }

    @Override
    public void handle(CustomerProfileChangedIE event) {
        CustomerId id = new CustomerId(event.customerId());
        boolean newer = customers.find(id).map(known -> !known.asOf().isAfter(event.occurredAt())).orElse(true);
        if (!newer) {
            return;
        }
        customers.save(new CustomerProfile(
                id,
                event.account(),
                new HomeAddress(event.address(), event.city(), event.arrivalNote()),
                event.occurredAt()));
    }
}
