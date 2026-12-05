package com.homa.homeowner.infra.event;

import com.homa.homeowner.usecase.port.out.HomeownerIEPublisher;
import com.homa.ie.port.HomeownerIE;
import com.homa.shared.outbox.OutboxPublisher;

/** The Homeowner context's one event publisher: the event goes to the outbox in the transaction that changed the state. */
public final class OutboxHomeownerIEPublisher implements HomeownerIEPublisher {

    private final OutboxPublisher outbox;

    public OutboxHomeownerIEPublisher(OutboxPublisher outbox) {
        this.outbox = outbox;
    }

    @Override
    public void publish(HomeownerIE event) {
        outbox.publish(event);
    }
}
