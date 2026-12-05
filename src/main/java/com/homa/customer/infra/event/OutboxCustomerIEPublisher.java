package com.homa.customer.infra.event;

import com.homa.customer.usecase.port.out.CustomerIEPublisher;
import com.homa.ie.port.CustomerIE;
import com.homa.shared.outbox.OutboxPublisher;

/** The Customer context's one event publisher: the event goes to the outbox in the transaction that changed the state. */
public final class OutboxCustomerIEPublisher implements CustomerIEPublisher {

    private final OutboxPublisher outbox;

    public OutboxCustomerIEPublisher(OutboxPublisher outbox) {
        this.outbox = outbox;
    }

    @Override
    public void publish(CustomerIE event) {
        outbox.publish(event);
    }
}
