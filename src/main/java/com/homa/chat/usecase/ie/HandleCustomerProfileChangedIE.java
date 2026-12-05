package com.homa.chat.usecase.ie;

import com.homa.chat.domain.CustomerId;
import com.homa.chat.usecase.port.in.CustomerProfileChangedIEHandler;
import com.homa.chat.usecase.port.out.CustomerDirectory;
import com.homa.ie.events.CustomerProfileChangedIE;

/** A customer registered or changed their profile: Chat keeps only who they are and which account they sign in with. */
public final class HandleCustomerProfileChangedIE implements CustomerProfileChangedIEHandler {

    private final CustomerDirectory customers;

    public HandleCustomerProfileChangedIE(CustomerDirectory customers) {
        this.customers = customers;
    }

    @Override
    public void handle(CustomerProfileChangedIE event) {
        customers.save(new CustomerId(event.customerId()), event.account());
    }
}
