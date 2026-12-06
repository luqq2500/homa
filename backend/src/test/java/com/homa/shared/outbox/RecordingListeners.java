package com.homa.shared.outbox;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.springframework.context.ApplicationEventPublisher;

/** Stands for the listeners of every context: records what they receive, and can be told to do work or to fail. */
final class RecordingListeners implements ApplicationEventPublisher {

    private final List<Object> received = new ArrayList<>();
    private Consumer<Object> behaviour = event -> {};

    @Override
    public void publishEvent(Object event) {
        behaviour.accept(event);
        received.add(event);
    }

    /** What the listeners handled without failing, in order. */
    List<Object> received() {
        return received;
    }

    void behaveAs(Consumer<Object> behaviour) {
        this.behaviour = behaviour;
    }

    void failWith(String message) {
        behaveAs(event -> {
            throw new IllegalStateException(message);
        });
    }

    void recover() {
        behaveAs(event -> {});
    }
}
