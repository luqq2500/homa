package com.homa.shared.outbox;

import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Delivery is at least once, so a handler asks here whether it has seen an event. Call it in the transaction of the
 * handler's own work: if the work fails, the mark is undone with it and the retry handles the event again.
 */
public final class ProcessedEvents {

    private final JdbcClient jdbc;

    public ProcessedEvents(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** True the first time the handler sees the event, false for every time after. */
    public boolean firstTime(String handler, UUID eventId) {
        return jdbc.sql("insert into processed_events (handler, event_id) values (:handler, :eventId) on conflict do nothing")
                .param("handler", handler)
                .param("eventId", eventId)
                .update() == 1;
    }
}
