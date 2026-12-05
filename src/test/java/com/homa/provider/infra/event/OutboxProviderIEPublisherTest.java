package com.homa.provider.infra.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.ie.events.PayoutAccountChangedIE;
import com.homa.ie.events.ProviderCalendarSyncedIE;
import com.homa.ie.events.ProviderTermsChangedIE;
import com.homa.ie.port.ProviderIE;
import com.homa.kernel.Money;
import com.homa.kernel.TimeInterval;
import com.homa.shared.outbox.OutboxDelivery;
import com.homa.shared.outbox.OutboxEventSerializer;
import com.homa.shared.outbox.OutboxPublisher;
import com.homa.shared.outbox.OutboxStore;
import com.homa.testsupport.PostgresTestDatabase;
import com.homa.testsupport.RecordingListeners;
import com.homa.testsupport.SettableClock;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

class OutboxProviderIEPublisherTest {

    private static final Instant AT = Instant.parse("2026-12-07T12:00:00Z");

    private final RecordingListeners listeners = new RecordingListeners();
    private final OutboxEventSerializer serializer = new OutboxEventSerializer();
    private JdbcClient jdbc;
    private TransactionTemplate transaction;
    private OutboxProviderIEPublisher publisher;

    @BeforeEach
    void freshSchema() {
        DataSource dataSource = PostgresTestDatabase.freshMigratedSchema();
        jdbc = JdbcClient.create(dataSource);
        DataSourceTransactionManager transactions = new DataSourceTransactionManager(dataSource);
        transaction = new TransactionTemplate(transactions);
        TransactionTemplate inNewTransaction = new TransactionTemplate(transactions);
        inNewTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        OutboxStore store = new OutboxStore(jdbc, serializer, SettableClock.atStart());
        publisher = new OutboxProviderIEPublisher(new OutboxPublisher(store, new OutboxDelivery(listeners, store), inNewTransaction));
    }

    private static ProviderTermsChangedIE terms() {
        return new ProviderTermsChangedIE(
                "e-1",
                AT,
                "provider-1",
                "GOOGLE:google-azman",
                true,
                Set.of("kitchen cleaning"),
                Set.of("vacuum cleaner"),
                Set.of("Salak Tinggi"),
                Money.ofRinggit(25),
                Money.ofRinggit(20),
                "REQUEST",
                120,
                30,
                1,
                60,
                List.of(new ProviderTermsChangedIE.WorkingDay("MONDAY", "08:00", "18:00")),
                2);
    }

    private static ProviderCalendarSyncedIE calendar() {
        return new ProviderCalendarSyncedIE(
                "e-2",
                AT,
                "provider-1",
                List.of(new TimeInterval(Instant.parse("2026-12-08T06:00:00Z"), Instant.parse("2026-12-08T08:00:00Z"))));
    }

    private static PayoutAccountChangedIE payout() {
        return new PayoutAccountChangedIE("e-3", AT, "provider-1", "acct_maybank", true);
    }

    @Test
    @Tag("SETUP-2")
    void anEventIsWrittenToTheOutboxInTheTransactionAndDeliveredAfterTheCommit() {
        transaction.executeWithoutResult(status -> publisher.publish(payout()));

        assertThat(jdbc.sql("SELECT count(*) FROM outbox WHERE event_id = 'e-3' AND delivered_at IS NOT NULL")
                        .query(Integer.class)
                        .single())
                .isEqualTo(1);
        assertThat(listeners.delivered()).containsExactly(payout());
    }

    @Test
    @Tag("SETUP-2")
    void aRolledBackChangeLeavesNoEvent() {
        transaction.executeWithoutResult(status -> {
            publisher.publish(payout());
            status.setRollbackOnly();
        });

        assertThat(jdbc.sql("SELECT count(*) FROM outbox").query(Integer.class).single()).isZero();
        assertThat(listeners.delivered()).isEmpty();
    }

    @Test
    void anEventIsNotPublishedOutsideATransaction() {
        assertThatThrownBy(() -> publisher.publish(payout())).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @Tag("OFFER-1")
    void everyProviderEventSurvivesTheOutboxExactly() {
        for (ProviderIE event : List.<ProviderIE>of(terms(), calendar(), payout())) {
            String type = serializer.typeOf(event);

            assertThat(serializer.fromJson(type, serializer.toJson(event))).isEqualTo(event);
        }
    }
}
