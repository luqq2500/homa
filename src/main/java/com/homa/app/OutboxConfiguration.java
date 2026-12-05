package com.homa.app;

import com.homa.shared.outbox.OutboxDelivery;
import com.homa.shared.outbox.OutboxEventSerializer;
import com.homa.shared.outbox.OutboxPublisher;
import com.homa.shared.outbox.OutboxStore;
import com.homa.shared.outbox.ProcessedMessageStore;
import java.time.Clock;
import java.time.Duration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/** Wires the outbox. A context's event publisher is given the {@link OutboxPublisher}; its listeners, the stores. */
@Configuration
class OutboxConfiguration {

    /** The system clock, unless the application was started with another one. */
    @Bean
    @ConditionalOnMissingBean(Clock.class)
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    OutboxEventSerializer outboxEventSerializer() {
        return new OutboxEventSerializer();
    }

    @Bean
    OutboxStore outboxStore(JdbcClient jdbc, OutboxEventSerializer serializer, Clock clock) {
        return new OutboxStore(jdbc, serializer, clock);
    }

    @Bean
    ProcessedMessageStore processedMessageStore(JdbcClient jdbc, Clock clock) {
        return new ProcessedMessageStore(jdbc, clock);
    }

    @Bean
    OutboxDelivery outboxDelivery(ApplicationEventPublisher listeners, OutboxStore store) {
        return new OutboxDelivery(listeners, store);
    }

    @Bean
    OutboxPublisher outboxPublisher(OutboxStore store, OutboxDelivery delivery, PlatformTransactionManager transactions) {
        TransactionTemplate inNewTransaction = new TransactionTemplate(transactions);
        inNewTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        return new OutboxPublisher(store, delivery, inNewTransaction);
    }

    @Bean
    OutboxRelay outboxRelay(
            OutboxStore store,
            OutboxEventSerializer serializer,
            OutboxDelivery delivery,
            PlatformTransactionManager transactions,
            Clock clock,
            @Value("${homa.outbox.grace:PT30S}") Duration grace,
            @Value("${homa.outbox.batch-size:100}") int batchSize) {
        return new OutboxRelay(store, serializer, delivery, new TransactionTemplate(transactions), clock, grace, batchSize);
    }
}
