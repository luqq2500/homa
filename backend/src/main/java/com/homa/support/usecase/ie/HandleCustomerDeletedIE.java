package com.homa.support.usecase.ie;

import com.homa.ie.events.CustomerDeletedIE;
import com.homa.support.usecase.port.in.CustomerDeletedIEHandler;
import com.homa.support.usecase.port.out.CustomerContacts;

public final class HandleCustomerDeletedIE implements CustomerDeletedIEHandler {

    private final CustomerContacts customers;

    public HandleCustomerDeletedIE(CustomerContacts customers) {
        this.customers = customers;
    }

    @Override
    public void handle(CustomerDeletedIE event) {
        customers.delete(event.customerId());
    }
}
