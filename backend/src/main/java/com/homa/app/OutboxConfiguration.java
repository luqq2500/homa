package com.homa.app;

import com.homa.shared.outbox.EventCodec;
import com.homa.shared.outbox.EventTypes;
import com.homa.shared.outbox.OutboxAppender;
import com.homa.shared.outbox.OutboxRelay;
import com.homa.shared.outbox.ProcessedEvents;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.transaction.PlatformTransactionManager;

/** Wires the outbox (plan §3.3). Switched off only where no database exists, such as the contract check. */
@Configuration
@EnableScheduling
@ConditionalOnProperty(prefix = "homa.outbox", name = "enabled", matchIfMissing = true)
class OutboxConfiguration {

    @Bean
    EventTypes eventTypes(@Value("${homa.outbox.event-package:com.homa.ie.events}") String eventPackage) {
        return EventTypes.scan(eventPackage);
    }

    @Bean
    EventCodec eventCodec(EventTypes types) {
        return new EventCodec(types);
    }

    @Bean
    OutboxRelay outboxRelay(JdbcClient jdbc, PlatformTransactionManager transactions, EventCodec codec,
            ApplicationEventPublisher listeners) {
        return new OutboxRelay(jdbc, transactions, codec, listeners);
    }

    @Bean
    OutboxAppender outboxAppender(JdbcClient jdbc, EventCodec codec, OutboxRelay relay) {
        return new OutboxAppender(jdbc, codec, relay);
    }

    @Bean
    ProcessedEvents processedEvents(JdbcClient jdbc) {
        return new ProcessedEvents(jdbc);
    }

    @Bean
    OutboxSweeper outboxSweeper(OutboxRelay relay) {
        return new OutboxSweeper(relay);
    }
}
