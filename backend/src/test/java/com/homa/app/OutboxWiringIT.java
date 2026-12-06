package com.homa.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.homa.shared.outbox.OutboxAppender;
import com.homa.shared.outbox.SomethingHappenedIE;
import com.homa.testsupport.TestDatabase;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

/** The whole application against a real Postgres: it starts, migrates, answers /health, and delivers a committed event to a listener. */
@SpringBootTest(properties = {"homa.outbox.event-package=com.homa.shared.outbox", "homa.outbox.sweep-interval=200ms"})
@AutoConfigureMockMvc
class OutboxWiringIT {

    static class AListenerInAnotherContext {
        final List<Object> heard = new ArrayList<>();

        @EventListener
        void on(SomethingHappenedIE event) {
            heard.add(event);
        }
    }

    @TestConfiguration
    static class Listeners {
        @Bean
        AListenerInAnotherContext listener() {
            return new AListenerInAnotherContext();
        }
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", TestDatabase::url);
        registry.add("spring.datasource.username", TestDatabase::username);
        registry.add("spring.datasource.password", TestDatabase::password);
    }

    @Autowired MockMvc mvc;
    @Autowired OutboxAppender appender;
    @Autowired TransactionTemplate transaction;
    @Autowired JdbcClient jdbc;
    @Autowired AListenerInAnotherContext listener;

    @BeforeEach
    void startFromAnEmptyDatabase() {
        TestDatabase.empty();
        listener.heard.clear();
    }

    @Test
    void healthAnswersWithTheDatabaseAttached() throws Exception {
        mvc.perform(get("/health")).andExpect(status().isOk());
    }

    @Test
    void theSweepDispatchesAnEventThatCommittedButWasNeverDispatched() {
        UUID eventId = UUID.randomUUID();
        jdbc.sql("""
                insert into outbox (event_id, event_type, payload, occurred_at)
                values (:id, 'SomethingHappenedIE', cast(:payload as jsonb), now())
                """)
                .param("id", eventId)
                .param("payload", "{\"eventId\":\"" + eventId + "\",\"occurredAt\":\"2026-12-12T02:00:00Z\","
                        + "\"what\":\"the process stopped after commit\",\"amount\":{\"sen\":1}}")
                .update();

        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(listener.heard).hasSize(1));
    }

    @Test
    void aCommittedEventReachesAListenerInAnotherContext() {
        SomethingHappenedIE event = SomethingHappenedIE.of("Reservation requested");

        transaction.executeWithoutResult(status -> appender.append(event));

        assertThat(listener.heard).containsExactly(event);
        assertThat(jdbc.sql("select count(*) from outbox where dispatched_at is not null").query(Integer.class).single())
                .isEqualTo(1);
    }
}
