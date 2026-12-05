package com.homa.support.infra.event;

import com.homa.ie.port.SupportIE;
import com.homa.shared.outbox.OutboxPublisher;
import com.homa.support.usecase.port.out.SupportIEPublisher;

/** The Support context's one event publisher: the event goes to the outbox in the transaction that changed the state. */
public final class OutboxSupportIEPublisher implements SupportIEPublisher {

    private final OutboxPublisher outbox;

    public OutboxSupportIEPublisher(OutboxPublisher outbox) {
        this.outbox = outbox;
    }

    @Override
    public void publish(SupportIE event) {
        outbox.publish(event);
    }
}
