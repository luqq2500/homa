package com.homa.payment.infra.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.ie.events.PaymentConfirmedIE;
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

class OutboxPaymentIEPublisherTest {

    private static final Instant AT = Instant.parse("2026-12-07T12:00:00Z");

    private final RecordingListeners listeners = new RecordingListeners();
    private final OutboxEventSerializer serializer = new OutboxEventSerializer();
    private JdbcClient jdbc;
    private TransactionTemplate transaction;
    private OutboxPaymentIEPublisher publisher;

    @BeforeEach
    void freshSchema() {
        DataSource dataSource = PostgresTestDatabase.freshMigratedSchema();
        jdbc = JdbcClient.create(dataSource);
        DataSourceTransactionManager transactions = new DataSourceTransactionManager(dataSource);
        transaction = new TransactionTemplate(transactions);
        TransactionTemplate inNewTransaction = new TransactionTemplate(transactions);
        inNewTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        OutboxStore store = new OutboxStore(jdbc, serializer, SettableClock.atStart());
        publisher = new OutboxPaymentIEPublisher(
                new OutboxPublisher(store, new OutboxDelivery(listeners, store), inNewTransaction));
    }

    private static PaymentConfirmedIE aisyahsPayment() {
        return new PaymentConfirmedIE("e-1", AT, "checkout-1", AT);
    }

    @Test
    @Tag("PAID-1")
    void aConfirmedPaymentIsWrittenToTheOutboxInTheTransactionAndDeliveredAfterTheCommit() {
        transaction.executeWithoutResult(status -> publisher.publish(aisyahsPayment()));

        assertThat(jdbc.sql("SELECT count(*) FROM outbox WHERE event_id = 'e-1' AND delivered_at IS NOT NULL")
                        .query(Integer.class)
                        .single())
                .isEqualTo(1);
        assertThat(listeners.delivered()).containsExactly(aisyahsPayment());
    }

    @Test
    @Tag("RES-13")
    void aRolledBackConfirmationLeavesNoEvent() {
        transaction.executeWithoutResult(status -> {
            publisher.publish(aisyahsPayment());
            status.setRollbackOnly();
        });

        assertThat(jdbc.sql("SELECT count(*) FROM outbox").query(Integer.class).single()).isZero();
        assertThat(listeners.delivered()).isEmpty();
    }

    @Test
    void anEventIsNotPublishedOutsideATransaction() {
        assertThatThrownBy(() -> publisher.publish(aisyahsPayment())).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @Tag("PAID-1")
    void theConfirmedPaymentSurvivesTheOutboxExactly() {
        String type = serializer.typeOf(aisyahsPayment());

        assertThat(serializer.fromJson(type, serializer.toJson(aisyahsPayment()))).isEqualTo(aisyahsPayment());
    }
}
