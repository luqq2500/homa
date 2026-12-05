package com.homa.app;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.ie.port.IntegrationEvent;
import com.homa.shared.outbox.OutboxDelivery;
import com.homa.shared.outbox.OutboxEventSerializer;
import com.homa.shared.outbox.OutboxStore;
import com.homa.shared.outbox.ProcessedMessageStore;
import com.homa.testsupport.PostgresTestDatabase;
import com.homa.testsupport.RecordingListeners;
import com.homa.testsupport.SampleCreatedIE;
import com.homa.testsupport.SettableClock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

class OutboxRelayTest {

    private static final Duration GRACE = Duration.ofSeconds(30);

    private final SettableClock clock = SettableClock.atStart();
    private final RecordingListeners listeners = new RecordingListeners();
    private JdbcClient jdbc;
    private ProcessedMessageStore processed;
    private OutboxStore store;
    private OutboxRelay relay;
    private OutboxEventSerializer serializer;
    private DataSourceTransactionManager transactions;

    @BeforeEach
    void freshSchema() {
        DataSource dataSource = PostgresTestDatabase.freshMigratedSchema();
        jdbc = JdbcClient.create(dataSource);
        transactions = new DataSourceTransactionManager(dataSource);
        serializer = new OutboxEventSerializer();
        store = new OutboxStore(jdbc, serializer, clock);
        processed = new ProcessedMessageStore(jdbc, clock);
        relay = relayTo(listeners, 2);
    }

    private OutboxRelay relayTo(ApplicationEventPublisher to, int batchSize) {
        return new OutboxRelay(
                store,
                serializer,
                new OutboxDelivery(to, store),
                new TransactionTemplate(transactions),
                clock,
                GRACE,
                batchSize);
    }

    private void append(String eventId) {
        store.append(SampleCreatedIE.of(eventId, clock.instant()));
    }

    private boolean isDelivered(String eventId) {
        return jdbc.sql("SELECT delivered_at IS NOT NULL FROM outbox WHERE event_id = :id")
                .param("id", eventId)
                .query(Boolean.class)
                .single();
    }

    @Test
    void anEventPastTheGraceIsDeliveredAndMarkedDelivered() {
        append("event-1");
        clock.advance(GRACE.plusSeconds(1));

        relay.relay();

        assertThat(listeners.deliveredIds()).containsExactly("event-1");
        assertThat(isDelivered("event-1")).isTrue();
    }

    @Test
    void anEventStillInsideTheGraceIsLeftToItsOwnDelivery() {
        append("event-1");
        clock.advance(GRACE.minusSeconds(1));

        relay.relay();

        assertThat(listeners.delivered()).isEmpty();
        assertThat(isDelivered("event-1")).isFalse();
    }

    @Test
    void anEventAtExactlyTheGraceIsDelivered() {
        append("event-1");
        clock.advance(GRACE);

        relay.relay();

        assertThat(listeners.deliveredIds()).containsExactly("event-1");
    }

    @Test
    void aRunDeliversAtMostOneBatchOldestFirst() {
        append("event-1");
        clock.advance(Duration.ofSeconds(1));
        append("event-2");
        clock.advance(Duration.ofSeconds(1));
        append("event-3");
        clock.advance(GRACE);

        relay.relay();
        assertThat(listeners.deliveredIds()).containsExactly("event-1", "event-2");

        relay.relay();
        assertThat(listeners.deliveredIds()).containsExactly("event-1", "event-2", "event-3");
    }

    @Test
    void aDeliveredEventIsNotDeliveredAgain() {
        append("event-1");
        clock.advance(GRACE);

        relay.relay();
        relay.relay();

        assertThat(listeners.deliveredIds()).containsExactly("event-1");
    }

    @Test
    void anEventThatFailsStaysForTheNextRunWithoutStoppingTheOthers() {
        append("event-1");
        append("event-2");
        clock.advance(GRACE);
        listeners.failWhen(event -> event.eventId().equals("event-1"));

        relay.relay();

        assertThat(listeners.deliveredIds()).containsExactly("event-2");
        assertThat(isDelivered("event-1")).isFalse();
        assertThat(isDelivered("event-2")).isTrue();

        listeners.failWhen(event -> false);
        relay.relay();

        assertThat(listeners.deliveredIds()).containsExactly("event-2", "event-1");
        assertThat(isDelivered("event-1")).isTrue();
    }

    @Test
    void anEventOfAnUnknownTypeStaysInTheOutboxWithoutStoppingTheOthers() {
        jdbc.sql("""
                        INSERT INTO outbox (event_id, type, payload, occurred_at, created_at)
                        VALUES ('event-0', 'com.homa.Missing', '{}', now(), now() - interval '1 day')""")
                .update();
        append("event-1");
        clock.advance(GRACE);

        relay.relay();

        assertThat(listeners.deliveredIds()).containsExactly("event-1");
        assertThat(isDelivered("event-0")).isFalse();
    }

    @Test
    void aReplayedEventIsHandledOnlyOnceByAListenerThatChecksTheProcessedStore() {
        List<String> handled = new ArrayList<>();
        ApplicationEventPublisher idempotentListener = event -> {
            IntegrationEvent integrationEvent = (IntegrationEvent) event;
            if (processed.firstTime(integrationEvent.eventId(), "chat")) {
                handled.add(integrationEvent.eventId());
            }
        };
        OutboxRelay relayToListener = relayTo(idempotentListener, 10);
        append("event-1");
        clock.advance(GRACE);

        relayToListener.relay();
        jdbc.sql("UPDATE outbox SET delivered_at = NULL WHERE event_id = 'event-1'").update();
        relayToListener.relay();

        assertThat(handled).containsExactly("event-1");
        assertThat(isDelivered("event-1")).isTrue();
    }

    @Test
    void aFailedListenerRollsBackItsProcessedRecordSoTheRetryHandlesTheEvent() {
        List<String> handled = new ArrayList<>();
        boolean[] failOnce = {true};
        ApplicationEventPublisher flakyListener = event -> {
            IntegrationEvent integrationEvent = (IntegrationEvent) event;
            if (processed.firstTime(integrationEvent.eventId(), "chat")) {
                if (failOnce[0]) {
                    failOnce[0] = false;
                    throw new IllegalStateException("Crashed after recording the event");
                }
                handled.add(integrationEvent.eventId());
            }
        };
        OutboxRelay relayToListener = relayTo(flakyListener, 10);
        append("event-1");
        clock.advance(GRACE);

        relayToListener.relay();
        assertThat(handled).isEmpty();
        assertThat(isDelivered("event-1")).isFalse();

        relayToListener.relay();
        assertThat(handled).containsExactly("event-1");
        assertThat(isDelivered("event-1")).isTrue();
    }
}
