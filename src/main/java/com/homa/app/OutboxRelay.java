package com.homa.app;

import com.homa.shared.outbox.OutboxDelivery;
import com.homa.shared.outbox.OutboxEntry;
import com.homa.shared.outbox.OutboxEventSerializer;
import com.homa.shared.outbox.OutboxStore;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Retries every event that is still undelivered, every minute. An event gets a short grace after it is written,
 * so the relay does not race the in-process delivery that follows the commit.
 *
 * <p>Each event is delivered in its own transaction, holding a lock on its outbox row. A failing event rolls
 * back alone and is tried again on the next run, and two relays never deliver the same event together.
 * Listeners are idempotent by event ID, so a retry after a half-finished delivery changes nothing.
 */
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxStore store;
    private final OutboxEventSerializer serializer;
    private final OutboxDelivery delivery;
    private final TransactionTemplate inTransaction;
    private final Clock clock;
    private final Duration grace;
    private final int batchSize;

    public OutboxRelay(
            OutboxStore store,
            OutboxEventSerializer serializer,
            OutboxDelivery delivery,
            TransactionTemplate inTransaction,
            Clock clock,
            Duration grace,
            int batchSize) {
        this.store = store;
        this.serializer = serializer;
        this.delivery = delivery;
        this.inTransaction = inTransaction;
        this.clock = clock;
        this.grace = grace;
        this.batchSize = batchSize;
    }

    @Scheduled(fixedDelayString = "${homa.outbox.relay-delay:PT1M}")
    public void relay() {
        Instant cutoff = clock.instant().minus(grace);
        for (String eventId : store.undeliveredUpTo(cutoff, batchSize)) {
            try {
                inTransaction.executeWithoutResult(status -> store.claim(eventId).ifPresent(this::deliver));
            } catch (RuntimeException e) {
                log.warn("Event {} was not delivered; it stays in the outbox for the next run", eventId, e);
            }
        }
    }

    private void deliver(OutboxEntry entry) {
        delivery.deliver(serializer.fromJson(entry.type(), entry.payload()));
    }
}
