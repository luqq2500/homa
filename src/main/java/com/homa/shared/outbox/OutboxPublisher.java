package com.homa.shared.outbox;

import com.homa.ie.port.IntegrationEvent;
import com.homa.shared.persistence.Retrying;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * What each context's event publisher calls. The event is written to the outbox in the caller's transaction,
 * and delivered in-process once that transaction commits. If the transaction rolls back, the event never
 * existed. If a listener loses to another change recorded first, delivery starts again from what is stored. If delivery
 * still fails after the commit, the event stays in the outbox for the relay.
 */
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);

    private final OutboxStore store;
    private final OutboxDelivery delivery;
    private final TransactionTemplate inNewTransaction;

    /** {@code inNewTransaction} must start a new transaction, because the caller's has just committed. */
    public OutboxPublisher(OutboxStore store, OutboxDelivery delivery, TransactionTemplate inNewTransaction) {
        this.store = store;
        this.delivery = delivery;
        this.inNewTransaction = inNewTransaction;
    }

    public void publish(IntegrationEvent event) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException(
                    "An event is published in the transaction that changed the state: " + event.eventId());
        }
        store.append(event);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                deliverNow(event);
            }
        });
    }

    private void deliverNow(IntegrationEvent event) {
        try {
            Retrying.onConcurrentChange(() -> inNewTransaction.executeWithoutResult(status -> delivery.deliver(event)));
        } catch (RuntimeException e) {
            log.warn("Event {} was not delivered after the commit; it stays in the outbox for the relay",
                    event.eventId(), e);
        }
    }
}
