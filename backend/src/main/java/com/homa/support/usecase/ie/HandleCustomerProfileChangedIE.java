package com.homa.support.usecase.ie;

import com.homa.ie.events.CustomerProfileChangedIE;
import com.homa.support.domain.CustomerContact;
import com.homa.support.usecase.port.in.CustomerProfileChangedIEHandler;
import com.homa.support.usecase.port.out.CustomerContacts;

public final class HandleCustomerProfileChangedIE implements CustomerProfileChangedIEHandler {

    private final CustomerContacts customers;

    public HandleCustomerProfileChangedIE(CustomerContacts customers) {
        this.customers = customers;
    }

    @Override
    public void handle(CustomerProfileChangedIE event) {
        customers.save(new CustomerContact(event.customerId(), event.name(), event.phone(), event.address(), event.city(), event.arrivalNote()));
    }
}
