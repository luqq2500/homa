package com.homa.testsupport;

import com.homa.ie.port.IntegrationEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import org.springframework.context.ApplicationEventPublisher;

/** Stands in for a context's event listeners: records what is delivered, and can be told to fail. */
public final class RecordingListeners implements ApplicationEventPublisher {

    private final List<IntegrationEvent> delivered = new ArrayList<>();
    private Predicate<IntegrationEvent> failing = event -> false;

    public void failWhen(Predicate<IntegrationEvent> failing) {
        this.failing = failing;
    }

    public List<IntegrationEvent> delivered() {
        return delivered;
    }

    public List<String> deliveredIds() {
        return delivered.stream().map(IntegrationEvent::eventId).toList();
    }

    @Override
    public void publishEvent(Object event) {
        IntegrationEvent integrationEvent = (IntegrationEvent) event;
        if (failing.test(integrationEvent)) {
            throw new IllegalStateException("A listener failed on " + integrationEvent.eventId());
        }
        delivered.add(integrationEvent);
    }
}
