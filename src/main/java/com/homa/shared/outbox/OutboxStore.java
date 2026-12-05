package com.homa.shared.outbox;

import com.homa.ie.port.IntegrationEvent;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * The outbox table. {@link #append} runs in the transaction that changed the state, so an event exists if and
 * only if the change was committed.
 */
public class OutboxStore {

    private final JdbcClient jdbc;
    private final OutboxEventSerializer serializer;
    private final Clock clock;

    public OutboxStore(JdbcClient jdbc, OutboxEventSerializer serializer, Clock clock) {
        this.jdbc = jdbc;
        this.serializer = serializer;
        this.clock = clock;
    }

    public void append(IntegrationEvent event) {
        jdbc.sql("""
                        INSERT INTO outbox (event_id, type, payload, occurred_at, created_at)
                        VALUES (:eventId, :type, :payload, :occurredAt, :createdAt)""")
                .param("eventId", event.eventId())
                .param("type", serializer.typeOf(event))
                .param("payload", serializer.toJson(event))
                .param("occurredAt", utc(event.occurredAt()))
                .param("createdAt", utc(clock.instant()))
                .update();
    }

    /** The oldest undelivered events written at or before {@code cutoff}, so a fresh event is left to its own delivery. */
    public List<String> undeliveredUpTo(Instant cutoff, int limit) {
        return jdbc.sql("""
                        SELECT event_id FROM outbox
                        WHERE delivered_at IS NULL AND created_at <= :cutoff
                        ORDER BY created_at, event_id
                        LIMIT :limit""")
                .param("cutoff", utc(cutoff))
                .param("limit", limit)
                .query(String.class)
                .list();
    }

    /**
     * Locks an undelivered event until the transaction ends. Empty when it was delivered meanwhile, or when
     * another relay holds it, so two relays never deliver the same event together.
     */
    public Optional<OutboxEntry> claim(String eventId) {
        return jdbc.sql("""
                        SELECT event_id, type, payload FROM outbox
                        WHERE event_id = :eventId AND delivered_at IS NULL
                        FOR UPDATE SKIP LOCKED""")
                .param("eventId", eventId)
                .query((rs, row) -> new OutboxEntry(rs.getString("event_id"), rs.getString("type"), rs.getString("payload")))
                .optional();
    }

    public void markDelivered(String eventId) {
        jdbc.sql("UPDATE outbox SET delivered_at = :at WHERE event_id = :eventId")
                .param("at", utc(clock.instant()))
                .param("eventId", eventId)
                .update();
    }

    private static OffsetDateTime utc(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
