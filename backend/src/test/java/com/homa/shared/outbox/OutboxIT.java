package com.homa.shared.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.testsupport.TestDatabase;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** The outbox against a real Postgres (plan §3.3, §7): events are written with the change and dispatched after commit. */
class OutboxIT {

    private DataSource dataSource;
    private JdbcClient jdbc;
    private TransactionTemplate transaction;
    private RecordingListeners listeners;
    private OutboxRelay relay;
    private OutboxAppender appender;

    @BeforeAll
    static void database() {
        TestDatabase.dataSource();
    }

    @BeforeEach
    void startFromAnEmptyDatabase() {
        dataSource = TestDatabase.dataSource();
        jdbc = JdbcClient.create(dataSource);
        jdbc.sql("create table if not exists handled (event_id uuid primary key)").update();
        TestDatabase.empty();

        PlatformTransactionManager transactions = new DataSourceTransactionManager(dataSource);
        transaction = new TransactionTemplate(transactions);
        EventCodec codec = new EventCodec(EventTypes.of(SomethingHappenedIE.class));
        listeners = new RecordingListeners();
        relay = new OutboxRelay(jdbc, transactions, codec, listeners);
        appender = new OutboxAppender(jdbc, codec, relay);
    }

    @Test
    void anEventIsDispatchedOnceTheChangeCommits() {
        SomethingHappenedIE requested = SomethingHappenedIE.of("Reservation requested");

        transaction.executeWithoutResult(status -> {
            appender.append(requested);
            assertThat(listeners.received()).as("nothing is dispatched before the change commits").isEmpty();
        });

        assertThat(listeners.received()).containsExactly(requested);
        assertThat(pendingCount()).isZero();
    }

    @Test
    void aRolledBackChangeLeavesNoEvent() {
        transaction.executeWithoutResult(status -> {
            appender.append(SomethingHappenedIE.of("Never happened"));
            status.setRollbackOnly();
        });

        assertThat(rowCount()).isZero();
        assertThat(listeners.received()).isEmpty();
    }

    @Test
    void anEventIsAppendedInTheTransactionOfItsChange() {
        assertThatThrownBy(() -> appender.append(SomethingHappenedIE.of("No transaction")))
                .isInstanceOf(IllegalStateException.class);
        assertThat(rowCount()).isZero();
    }

    @Test
    void anEventNobodyRegisteredIsRefusedBeforeItIsWritten() {
        OutboxAppender unregistered = new OutboxAppender(jdbc, new EventCodec(EventTypes.of()), relay);

        assertThatThrownBy(() -> transaction.executeWithoutResult(
                status -> unregistered.append(SomethingHappenedIE.of("Unknown"))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(rowCount()).isZero();
    }

    @Test
    void eventsAreDispatchedInTheOrderTheyWereWritten() {
        SomethingHappenedIE first = SomethingHappenedIE.of("first");
        SomethingHappenedIE second = SomethingHappenedIE.of("second");
        SomethingHappenedIE third = SomethingHappenedIE.of("third");

        transaction.executeWithoutResult(status -> {
            appender.append(first);
            appender.append(second);
            appender.append(third);
        });

        assertThat(listeners.received()).containsExactly(first, second, third);
    }

    @Test
    void aFailingListenerLeavesTheEventPendingAndCountsTheAttempt() {
        listeners.failWith("the Provider's inbox is down");

        transaction.executeWithoutResult(status -> {
            appender.append(SomethingHappenedIE.of("first"));
            appender.append(SomethingHappenedIE.of("second"));
        });

        assertThat(listeners.received()).isEmpty();
        assertThat(pendingCount()).isEqualTo(2);
        assertThat(attemptsOf("first")).isEqualTo(1);
        assertThat(lastErrorOf("first")).contains("the Provider's inbox is down");
        assertThat(attemptsOf("second")).as("later events wait for the failed one").isZero();
    }

    @Test
    void aFailedDispatchUndoesWhatTheListenersDid() {
        SomethingHappenedIE event = SomethingHappenedIE.of("paid");
        listeners.behaveAs(received -> {
            jdbc.sql("insert into handled (event_id) values (:id)").param("id", ((SomethingHappenedIE) received).eventId()).update();
            throw new IllegalStateException("the second listener failed");
        });

        transaction.executeWithoutResult(status -> appender.append(event));

        assertThat(jdbc.sql("select count(*) from handled").query(Integer.class).single()).isZero();
    }

    @Test
    void aPendingEventIsDispatchedByTheNextSweepOnceTheListenerRecovers() {
        SomethingHappenedIE first = SomethingHappenedIE.of("first");
        SomethingHappenedIE second = SomethingHappenedIE.of("second");
        listeners.failWith("down");
        transaction.executeWithoutResult(status -> {
            appender.append(first);
            appender.append(second);
        });
        listeners.recover();

        int dispatched = relay.dispatchPending();

        assertThat(dispatched).isEqualTo(2);
        assertThat(listeners.received()).containsExactly(first, second);
        assertThat(pendingCount()).isZero();
    }

    @Test
    void aDispatchedEventIsNeverDispatchedAgain() {
        transaction.executeWithoutResult(status -> appender.append(SomethingHappenedIE.of("once")));

        assertThat(relay.dispatchPending()).isZero();
        assertThat(listeners.received()).hasSize(1);
    }

    @Test
    void onlyOneSweepDispatchesAtATime() throws SQLException {
        SomethingHappenedIE event = SomethingHappenedIE.of("waits for the other sweep");

        try (Connection otherSweep = dataSource.getConnection()) {
            otherSweep.setAutoCommit(false);
            otherSweep.createStatement().execute("select pg_advisory_xact_lock(" + OutboxRelay.DISPATCH_LOCK + ")");

            transaction.executeWithoutResult(status -> appender.append(event));

            assertThat(listeners.received()).as("the other sweep holds the dispatch").isEmpty();
            assertThat(pendingCount()).isEqualTo(1);
            otherSweep.commit();
        }

        assertThat(relay.dispatchPending()).isEqualTo(1);
        assertThat(listeners.received()).containsExactly(event);
    }

    @Test
    void aRowThatCannotBeReadBlocksTheSweepAndSaysWhy() {
        jdbc.sql("insert into outbox (event_id, event_type, payload, occurred_at) values (:id, 'GoneIE', '{}', now())")
                .param("id", UUID.randomUUID()).update();
        transaction.executeWithoutResult(status -> appender.append(SomethingHappenedIE.of("behind it")));

        assertThat(relay.dispatchPending()).isZero();

        assertThat(listeners.received()).isEmpty();
        assertThat(jdbc.sql("select last_error from outbox where event_type = 'GoneIE'").query(String.class).single())
                .contains("GoneIE");
    }

    private int rowCount() {
        return jdbc.sql("select count(*) from outbox").query(Integer.class).single();
    }

    private int pendingCount() {
        return jdbc.sql("select count(*) from outbox where dispatched_at is null").query(Integer.class).single();
    }

    private int attemptsOf(String what) {
        return jdbc.sql("select attempts from outbox where payload ->> 'what' = :what").param("what", what)
                .query(Integer.class).single();
    }

    private String lastErrorOf(String what) {
        return jdbc.sql("select last_error from outbox where payload ->> 'what' = :what").param("what", what)
                .query(String.class).single();
    }
}
