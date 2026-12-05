package com.homa.shared.outbox;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Remembers which events a consumer has handled, so a replayed event changes nothing.
 *
 * <p>A context's event listener calls {@link #firstTime} in the same transaction as the handler's work. If the
 * work fails and rolls back, the record rolls back with it, and the replay handles the event for the first time.
 */
public class ProcessedMessageStore {

    private final JdbcClient jdbc;
    private final Clock clock;

    public ProcessedMessageStore(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    /** True the first time this consumer sees this event, and false on every replay. */
    public boolean firstTime(String eventId, String consumer) {
        int recorded = jdbc.sql("""
                        INSERT INTO processed_message (event_id, consumer, processed_at)
                        VALUES (:eventId, :consumer, :at)
                        ON CONFLICT DO NOTHING""")
                .param("eventId", eventId)
                .param("consumer", consumer)
                .param("at", OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC))
                .update();
        return recorded == 1;
    }
}
