package com.homa.provider.infra.event;

import com.homa.ie.port.ProviderIE;
import com.homa.provider.usecase.port.out.ProviderIEPublisher;
import com.homa.shared.outbox.OutboxPublisher;

/** The Provider context's one event publisher: the event goes to the outbox in the transaction that changed the state. */
public final class OutboxProviderIEPublisher implements ProviderIEPublisher {

    private final OutboxPublisher outbox;

    public OutboxProviderIEPublisher(OutboxPublisher outbox) {
        this.outbox = outbox;
    }

    @Override
    public void publish(ProviderIE event) {
        outbox.publish(event);
    }
}
