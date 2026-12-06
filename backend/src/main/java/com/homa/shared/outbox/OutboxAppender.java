package com.homa.shared.outbox;

import com.homa.ie.port.IntegrationEvent;
import java.sql.Timestamp;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Writes an integration event to the outbox in the caller's transaction, so the event exists exactly when the change
 * that caused it does. Once that transaction commits, the relay dispatches it in-process.
 */
public final class OutboxAppender {

    private final JdbcClient jdbc;
    private final EventCodec codec;
    private final OutboxRelay relay;

    public OutboxAppender(JdbcClient jdbc, EventCodec codec, OutboxRelay relay) {
        this.jdbc = jdbc;
        this.codec = codec;
        this.relay = relay;
    }

    public void append(IntegrationEvent event) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("An event is appended in the transaction of the change that caused it");
        }
        jdbc.sql("""
                insert into outbox (event_id, event_type, payload, occurred_at)
                values (:eventId, :type, cast(:payload as jsonb), :occurredAt)
                """)
                .param("eventId", event.eventId())
                .param("type", codec.typeOf(event))
                .param("payload", codec.toJson(event))
                .param("occurredAt", Timestamp.from(event.occurredAt()))
                .update();
        dispatchWhenTheChangeCommits();
    }

    /** One sweep per transaction, however many events it appended. */
    private void dispatchWhenTheChangeCommits() {
        boolean registered = TransactionSynchronizationManager.getSynchronizations().stream()
                .anyMatch(DispatchAfterCommit.class::isInstance);
        if (!registered) {
            TransactionSynchronizationManager.registerSynchronization(new DispatchAfterCommit(relay));
        }
    }

    private record DispatchAfterCommit(OutboxRelay relay) implements TransactionSynchronization {
        @Override
        public void afterCommit() {
            relay.dispatchAfterCommit();
        }
    }
}
