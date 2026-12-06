package com.homa.shared.outbox;

import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Dispatches pending outbox rows to the listeners of their event, oldest first and one at a time. Each event is
 * dispatched in its own transaction together with what its listeners write, so a failing listener undoes the lot and
 * the event stays pending. A failure stops the sweep, because later events may depend on the failed one. Only one sweep
 * dispatches at a time, across every instance of the deployable.
 */
public final class OutboxRelay {

    /** Held for the length of one dispatch transaction. */
    static final long DISPATCH_LOCK = 7_340_117L;

    private static final Logger LOG = LoggerFactory.getLogger(OutboxRelay.class);
    private static final int ERROR_LENGTH = 2000;

    private record Pending(long seq, String type, String payload) {}

    /** What one dispatch transaction did. */
    private sealed interface Outcome permits Step, Failed {}

    private enum Step implements Outcome { DISPATCHED, NOTHING_TO_DISPATCH }

    private record Failed(Pending event, RuntimeException cause) implements Outcome {}

    private final JdbcClient jdbc;
    private final EventCodec codec;
    private final ApplicationEventPublisher listeners;
    private final TransactionTemplate transaction;

    public OutboxRelay(JdbcClient jdbc, PlatformTransactionManager transactions, EventCodec codec,
            ApplicationEventPublisher listeners) {
        this.jdbc = jdbc;
        this.codec = codec;
        this.listeners = listeners;
        this.transaction = new TransactionTemplate(transactions);
        // Also correct when called from afterCommit, where the committed transaction is still bound to the thread.
        this.transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /** Dispatches every pending event it can and returns how many it dispatched. */
    public int dispatchPending() {
        int dispatched = 0;
        while (true) {
            Outcome result = transaction.execute(this::dispatchNext);
            if (result == Step.DISPATCHED) {
                dispatched++;
            } else {
                if (result instanceof Failed failed) {
                    recordFailure(failed);
                }
                return dispatched;
            }
        }
    }

    /** For the commit of a change that appended events. The change is already committed; a failure here is for the next sweep. */
    void dispatchAfterCommit() {
        try {
            dispatchPending();
        } catch (RuntimeException e) {
            LOG.error("Dispatching after commit failed; the next sweep will retry", e);
        }
    }

    private Outcome dispatchNext(TransactionStatus status) {
        if (!holdsTheDispatchLock()) {
            return Step.NOTHING_TO_DISPATCH;
        }
        Optional<Pending> next = nextPending();
        if (next.isEmpty()) {
            return Step.NOTHING_TO_DISPATCH;
        }
        Pending event = next.get();
        try {
            listeners.publishEvent(codec.fromJson(event.type(), event.payload()));
        } catch (RuntimeException e) {
            status.setRollbackOnly();
            return new Failed(event, e);
        }
        jdbc.sql("update outbox set dispatched_at = now() where seq = :seq").param("seq", event.seq()).update();
        return Step.DISPATCHED;
    }

    private boolean holdsTheDispatchLock() {
        return Boolean.TRUE.equals(jdbc.sql("select pg_try_advisory_xact_lock(:key)")
                .param("key", DISPATCH_LOCK).query(Boolean.class).single());
    }

    private Optional<Pending> nextPending() {
        return jdbc.sql("""
                select seq, event_type, payload::text as payload
                from outbox where dispatched_at is null order by seq limit 1
                """)
                .query((rs, row) -> new Pending(rs.getLong("seq"), rs.getString("event_type"), rs.getString("payload")))
                .optional();
    }

    private void recordFailure(Failed failed) {
        LOG.error("Dispatching {} (outbox row {}) failed; it stays pending", failed.event().type(), failed.event().seq(), failed.cause());
        String error = String.valueOf(failed.cause());
        transaction.executeWithoutResult(status -> jdbc
                .sql("update outbox set attempts = attempts + 1, last_error = :error where seq = :seq")
                .param("error", error.length() > ERROR_LENGTH ? error.substring(0, ERROR_LENGTH) : error)
                .param("seq", failed.event().seq())
                .update());
    }
}
