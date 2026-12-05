package com.homa.shared.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.testsupport.PostgresTestDatabase;
import com.homa.testsupport.RecordingListeners;
import com.homa.testsupport.SampleCreatedIE;
import com.homa.testsupport.SettableClock;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

class OutboxPublisherTest {

    private final SettableClock clock = SettableClock.atStart();
    private final RecordingListeners listeners = new RecordingListeners();
    private final SampleCreatedIE event = SampleCreatedIE.of("event-1", SettableClock.START);
    private JdbcClient jdbc;
    private TransactionTemplate transaction;
    private OutboxPublisher publisher;

    @BeforeEach
    void freshSchema() {
        DataSource dataSource = PostgresTestDatabase.freshMigratedSchema();
        jdbc = JdbcClient.create(dataSource);
        DataSourceTransactionManager transactions = new DataSourceTransactionManager(dataSource);
        transaction = new TransactionTemplate(transactions);
        TransactionTemplate inNewTransaction = new TransactionTemplate(transactions);
        inNewTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        OutboxStore store = new OutboxStore(jdbc, new OutboxEventSerializer(), clock);
        publisher = new OutboxPublisher(store, new OutboxDelivery(listeners, store), inNewTransaction);
    }

    private int outboxRows() {
        return jdbc.sql("SELECT count(*) FROM outbox").query(Integer.class).single();
    }

    private boolean isDelivered() {
        return jdbc.sql("SELECT delivered_at IS NOT NULL FROM outbox WHERE event_id = 'event-1'")
                .query(Boolean.class)
                .single();
    }

    @Test
    void anEventIsInTheOutboxAtOnceButDeliveredOnlyAfterTheCommit() {
        transaction.executeWithoutResult(status -> {
            publisher.publish(event);

            assertThat(outboxRows()).isEqualTo(1);
            assertThat(listeners.delivered()).isEmpty();
        });

        assertThat(listeners.delivered()).containsExactly(event);
        assertThat(isDelivered()).isTrue();
    }

    @Test
    void aRolledBackTransactionLeavesNoEventAndDeliversNothing() {
        transaction.executeWithoutResult(status -> {
            publisher.publish(event);
            status.setRollbackOnly();
        });

        assertThat(outboxRows()).isZero();
        assertThat(listeners.delivered()).isEmpty();
    }

    @Test
    void publishingOutsideATransactionIsRefusedAndWritesNothing() {
        assertThatThrownBy(() -> publisher.publish(event))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("An event is published in the transaction that changed the state: event-1");

        assertThat(outboxRows()).isZero();
    }

    @Test
    void aListenerFailingAfterTheCommitLeavesTheCommittedEventUndeliveredForTheRelay() {
        listeners.failWhen(failing -> true);

        transaction.executeWithoutResult(status -> publisher.publish(event));

        assertThat(outboxRows()).isEqualTo(1);
        assertThat(isDelivered()).isFalse();
        assertThat(listeners.delivered()).isEmpty();
    }

    @Test
    void severalEventsInOneTransactionAreAllDeliveredAfterIt() {
        SampleCreatedIE second = SampleCreatedIE.of("event-2", SettableClock.START);

        transaction.executeWithoutResult(status -> {
            publisher.publish(event);
            publisher.publish(second);
        });

        assertThat(listeners.deliveredIds()).containsExactly("event-1", "event-2");
    }
}
