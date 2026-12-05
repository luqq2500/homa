package com.homa.shared.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.testsupport.PostgresTestDatabase;
import com.homa.testsupport.SampleCreatedIE;
import com.homa.testsupport.SettableClock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

class OutboxStoreTest {

    private final SettableClock clock = SettableClock.atStart();
    private final OutboxEventSerializer serializer = new OutboxEventSerializer();
    private JdbcClient jdbc;
    private OutboxStore store;
    private TransactionTemplate transaction;

    @BeforeEach
    void freshSchema() {
        DataSource dataSource = PostgresTestDatabase.freshMigratedSchema();
        jdbc = JdbcClient.create(dataSource);
        store = new OutboxStore(jdbc, serializer, clock);
        transaction = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
    }

    private SampleCreatedIE append(String eventId) {
        SampleCreatedIE event = SampleCreatedIE.of(eventId, clock.instant());
        store.append(event);
        return event;
    }

    private Optional<OutboxEntry> claimInItsOwnTransaction(String eventId) {
        return transaction.execute(status -> store.claim(eventId));
    }

    @Test
    void anAppendedEventIsStoredUndeliveredWithItsTypePayloadAndTimes() {
        SampleCreatedIE event = append("event-1");

        var row = jdbc.sql("SELECT type, payload, occurred_at, created_at, delivered_at FROM outbox WHERE event_id = 'event-1'")
                .query((rs, n) -> new Object[] {
                    rs.getString("type"),
                    rs.getString("payload"),
                    rs.getObject("occurred_at", OffsetDateTime.class).toInstant(),
                    rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                    rs.getObject("delivered_at", OffsetDateTime.class)
                })
                .single();

        assertThat(row[0]).isEqualTo("com.homa.testsupport.SampleCreatedIE");
        assertThat(row[1]).isEqualTo(serializer.toJson(event));
        assertThat(row[2]).isEqualTo(event.occurredAt());
        assertThat(row[3]).isEqualTo(clock.instant());
        assertThat(row[4]).isNull();
    }

    @Test
    void anEventCannotBeAppendedTwice() {
        append("event-1");

        assertThatThrownBy(() -> append("event-1")).isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void undeliveredEventsComeOldestFirstAndOnlyUpToTheCutoff() {
        append("event-a");
        clock.advance(Duration.ofSeconds(10));
        append("event-b");
        clock.advance(Duration.ofSeconds(10));
        append("event-c");

        assertThat(store.undeliveredUpTo(SettableClock.START.plusSeconds(10), 10)).containsExactly("event-a", "event-b");
        assertThat(store.undeliveredUpTo(SettableClock.START.plusSeconds(9), 10)).containsExactly("event-a");
        assertThat(store.undeliveredUpTo(SettableClock.START.minusSeconds(1), 10)).isEmpty();
    }

    @Test
    void undeliveredEventsAreCappedAtTheLimit() {
        append("event-a");
        clock.advance(Duration.ofSeconds(1));
        append("event-b");
        clock.advance(Duration.ofSeconds(1));
        append("event-c");

        assertThat(store.undeliveredUpTo(clock.instant(), 2)).containsExactly("event-a", "event-b");
    }

    @Test
    void aDeliveredEventIsNoLongerUndelivered() {
        append("event-a");
        append("event-b");

        store.markDelivered("event-a");

        assertThat(store.undeliveredUpTo(clock.instant(), 10)).containsExactly("event-b");
    }

    @Test
    void markingDeliveredRecordsWhenItWasDelivered() {
        append("event-a");
        clock.advance(Duration.ofSeconds(5));

        store.markDelivered("event-a");

        OffsetDateTime deliveredAt = jdbc.sql("SELECT delivered_at FROM outbox WHERE event_id = 'event-a'")
                .query(OffsetDateTime.class)
                .single();
        assertThat(deliveredAt.toInstant()).isEqualTo(SettableClock.START.plusSeconds(5));
    }

    @Test
    void claimingAnUndeliveredEventGivesItsTypeAndPayload() {
        SampleCreatedIE event = append("event-a");

        assertThat(claimInItsOwnTransaction("event-a")).contains(new OutboxEntry("event-a", serializer.typeOf(event), serializer.toJson(event)));
    }

    @Test
    void aDeliveredOrUnknownEventCannotBeClaimed() {
        append("event-a");
        store.markDelivered("event-a");

        assertThat(claimInItsOwnTransaction("event-a")).isEmpty();
        assertThat(claimInItsOwnTransaction("no-such-event")).isEmpty();
    }

    @Test
    void anEventAnotherTransactionHoldsIsSkippedUntilItIsReleased() {
        append("event-a");

        Optional<OutboxEntry> claimedMeanwhile = transaction.execute(status -> {
            assertThat(store.claim("event-a")).isPresent();
            return CompletableFuture.supplyAsync(() -> transaction.execute(other -> store.claim("event-a"))).join();
        });

        assertThat(claimedMeanwhile).isEmpty();
        assertThat(claimInItsOwnTransaction("event-a")).isPresent();
    }
}
