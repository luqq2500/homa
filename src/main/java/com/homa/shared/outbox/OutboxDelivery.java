package com.homa.shared.outbox;

import com.homa.ie.port.IntegrationEvent;
import org.springframework.context.ApplicationEventPublisher;

/**
 * Hands an event to its listeners in-process, then marks it delivered. If a listener throws, the event stays
 * undelivered for the relay to retry.
 */
public class OutboxDelivery {

    private final ApplicationEventPublisher listeners;
    private final OutboxStore store;

    public OutboxDelivery(ApplicationEventPublisher listeners, OutboxStore store) {
        this.listeners = listeners;
        this.store = store;
    }

    public void deliver(IntegrationEvent event) {
        listeners.publishEvent(event);
        store.markDelivered(event.eventId());
    }
}
