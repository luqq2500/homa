package com.homa.feedback.infra.event;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.ie.events.CustomerDataErasedIE;
import com.homa.ie.events.ReservationCompletedIE;
import com.homa.ie.port.IntegrationEvent;
import com.homa.kernel.Money;
import com.homa.shared.outbox.ProcessedMessageStore;
import com.homa.testsupport.PostgresTestDatabase;
import com.homa.testsupport.SettableClock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Each event Feedback listens to reaches its handler once. */
class FeedbackEventListenersTest {

    private static final Instant AT = Instant.parse("2026-12-12T06:00:00Z");

    private final List<IntegrationEvent> handled = new ArrayList<>();
    private FeedbackEventListeners listeners;

    @BeforeEach
    void freshSchema() {
        DataSource dataSource = PostgresTestDatabase.freshMigratedSchema();
        ProcessedMessageStore processed = new ProcessedMessageStore(JdbcClient.create(dataSource), SettableClock.atStart());
        listeners = new FeedbackEventListeners(processed, handled::add, handled::add);
    }

    private static ReservationCompletedIE completed() {
        return new ReservationCompletedIE(
                "e-1", AT, "reservation-1", "customer-1", "GOOGLE:google-customer", "kemas-home",
                "GOOGLE:google-provider", Money.ofRinggit(220), AT);
    }

    private static CustomerDataErasedIE erased() {
        return new CustomerDataErasedIE("e-2", AT, "customer-1");
    }

    @Test
    @Tag("RATE-1")
    void listenerDeliversEachEventToItsHandler() {
        listeners.on(completed());
        listeners.on(erased());

        assertThat(handled).containsExactly(completed(), erased());
    }

    @Test
    @Tag("RATE-1")
    void replayedEventIsIgnoredByEveryHandler() {
        listeners.on(completed());
        listeners.on(erased());
        listeners.on(completed());
        listeners.on(erased());

        assertThat(handled).containsExactly(completed(), erased());
    }
}
