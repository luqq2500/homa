package com.homa.reservation.infra.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.ie.events.CheckoutRejectedIE;
import com.homa.ie.events.CheckoutStartedIE;
import com.homa.ie.events.ReservationEndedIE;
import com.homa.ie.port.ReservationIE;
import com.homa.kernel.Money;
import com.homa.shared.outbox.OutboxDelivery;
import com.homa.shared.outbox.OutboxEventSerializer;
import com.homa.shared.outbox.OutboxPublisher;
import com.homa.shared.outbox.OutboxStore;
import com.homa.testsupport.PostgresTestDatabase;
import com.homa.testsupport.RecordingListeners;
import com.homa.testsupport.SettableClock;
import java.time.Instant;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

class OutboxReservationIEPublisherTest {

    private static final Instant AT = Instant.parse("2026-12-07T12:00:00Z");

    private final RecordingListeners listeners = new RecordingListeners();
    private final OutboxEventSerializer serializer = new OutboxEventSerializer();
    private JdbcClient jdbc;
    private TransactionTemplate transaction;
    private OutboxReservationIEPublisher publisher;

    @BeforeEach
    void freshSchema() {
        DataSource dataSource = PostgresTestDatabase.freshMigratedSchema();
        jdbc = JdbcClient.create(dataSource);
        DataSourceTransactionManager transactions = new DataSourceTransactionManager(dataSource);
        transaction = new TransactionTemplate(transactions);
        TransactionTemplate inNewTransaction = new TransactionTemplate(transactions);
        inNewTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        OutboxStore store = new OutboxStore(jdbc, serializer, SettableClock.atStart());
        publisher = new OutboxReservationIEPublisher(
                new OutboxPublisher(store, new OutboxDelivery(listeners, store), inNewTransaction));
    }

    private static CheckoutStartedIE aisyahsCheckout() {
        return new CheckoutStartedIE("e-1", AT, "checkout-1", "aisyah-1", "GOOGLE:google-aisyah", Money.ofRinggit(220));
    }

    private static CheckoutRejectedIE aisyahsCheckoutRejected() {
        return new CheckoutRejectedIE("e-2", AT, "checkout-1", "SLOT_TAKEN");
    }

    private static ReservationEndedIE aisyahsReservationEnded() {
        return new ReservationEndedIE(
                "e-3", AT, "checkout-1", "aisyah-1", "kemas-home", "DECLINED", null, Money.ofRinggit(220), Money.ofSen(0), AT, true);
    }

    @Test
    @Tag("RES-7")
    void aStartedCheckoutIsWrittenToTheOutboxInTheTransactionAndDeliveredAfterTheCommit() {
        transaction.executeWithoutResult(status -> publisher.publish(aisyahsCheckout()));

        assertThat(jdbc.sql("SELECT count(*) FROM outbox WHERE event_id = 'e-1' AND delivered_at IS NOT NULL")
                        .query(Integer.class)
                        .single())
                .isEqualTo(1);
        assertThat(listeners.delivered()).containsExactly(aisyahsCheckout());
    }

    @Test
    @Tag("RES-12")
    void aRejectedCheckoutAndAnEndedReservationAreDeliveredToo() {
        transaction.executeWithoutResult(status -> {
            publisher.publish(aisyahsCheckoutRejected());
            publisher.publish(aisyahsReservationEnded());
        });

        assertThat(listeners.delivered()).containsExactly(aisyahsCheckoutRejected(), aisyahsReservationEnded());
    }

    @Test
    @Tag("RES-17")
    void aRolledBackChangeLeavesNoEvent() {
        transaction.executeWithoutResult(status -> {
            publisher.publish(aisyahsReservationEnded());
            status.setRollbackOnly();
        });

        assertThat(jdbc.sql("SELECT count(*) FROM outbox").query(Integer.class).single()).isZero();
        assertThat(listeners.delivered()).isEmpty();
    }

    @Test
    void anEventIsNotPublishedOutsideATransaction() {
        assertThatThrownBy(() -> publisher.publish(aisyahsCheckout())).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @Tag("RES-7")
    void everyEventSurvivesTheOutboxExactly() {
        for (ReservationIE event : new ReservationIE[] {
            aisyahsCheckout(), aisyahsCheckoutRejected(), aisyahsReservationEnded()
        }) {
            assertThat(serializer.fromJson(serializer.typeOf(event), serializer.toJson(event))).isEqualTo(event);
        }
    }
}
