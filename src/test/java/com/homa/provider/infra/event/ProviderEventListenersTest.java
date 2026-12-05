package com.homa.provider.infra.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.ie.events.ProviderSuspendedIE;
import com.homa.ie.events.ProviderSuspensionLiftedIE;
import com.homa.ie.events.ReservationCompletedIE;
import com.homa.ie.events.ReservationEndedIE;
import com.homa.ie.events.ReservationRequestedIE;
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
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

class ProviderEventListenersTest {

    private static final Instant AT = Instant.parse("2026-12-07T12:00:00Z");

    private final List<IntegrationEvent> handled = new ArrayList<>();
    private ProcessedMessageStore processed;
    private TransactionTemplate transaction;

    @BeforeEach
    void freshSchema() {
        DataSource dataSource = PostgresTestDatabase.freshMigratedSchema();
        processed = new ProcessedMessageStore(JdbcClient.create(dataSource), SettableClock.atStart());
        transaction = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
    }

    private ProviderEventListeners listeners() {
        return new ProviderEventListeners(processed, handled::add, handled::add, handled::add, handled::add, handled::add);
    }

    private static ReservationRequestedIE requested() {
        return new ReservationRequestedIE("e-1", AT, "reservation-1", "aisyah-1", "GOOGLE:google-customer", "kemas-home",
                "GOOGLE:google-provider", AT, AT, AT);
    }

    private static ReservationEndedIE ended() {
        return new ReservationEndedIE(
                "e-2", AT, "reservation-1", "aisyah-1", "kemas-home", "CANCELLED", "PROVIDER_CANCELLED",
                Money.ofRinggit(220), Money.ofSen(0), AT, true);
    }

    private static ReservationCompletedIE completed() {
        return new ReservationCompletedIE(
                "e-3", AT, "reservation-1", "aisyah-1", "GOOGLE:google-customer", "kemas-home", "GOOGLE:google-provider",
                Money.ofRinggit(220), AT);
    }

    @Test
    @Tag("SETUP-8")
    void aMadeReservationIsHandedToItsHandlerOnce() {
        ProviderEventListeners listeners = listeners();

        listeners.on(requested());
        listeners.on(requested());

        assertThat(handled).containsExactly(requested());
    }

    @Test
    @Tag("SETUP-8")
    void anEndedReservationIsHandedToItsHandlerOnce() {
        ProviderEventListeners listeners = listeners();

        listeners.on(ended());
        listeners.on(ended());

        assertThat(handled).containsExactly(ended());
    }

    @Test
    @Tag("SETUP-8")
    void aCompletedJobIsHandedToItsHandlerOnce() {
        ProviderEventListeners listeners = listeners();

        listeners.on(completed());
        listeners.on(completed());

        assertThat(handled).containsExactly(completed());
    }

    @Test
    @Tag("SETUP-8")
    void aHandlerThatFailsIsNotRememberedSoTheEventIsHandledAgain() {
        ProviderEventListeners failing = new ProviderEventListeners(processed, handled::add, event -> {
            throw new IllegalStateException("The database is down");
        }, handled::add, handled::add, handled::add);

        assertThatThrownBy(() -> transaction.executeWithoutResult(status -> failing.on(ended())))
                .isInstanceOf(IllegalStateException.class);
        listeners().on(ended());

        assertThat(handled).containsExactly(ended());
    }

    @Test
    @Tag("SETUP-8")
    void listenerDeliversEachEventToItsHandler() {
        ProviderEventListeners listeners = listeners();

        listeners.on(requested());
        listeners.on(ended());
        listeners.on(completed());

        assertThat(handled).containsExactly(requested(), ended(), completed());
    }

    @Test
    @Tag("SETUP-8")
    void replayedEventIsIgnoredByEveryHandler() {
        ProviderEventListeners listeners = listeners();

        listeners.on(requested());
        listeners.on(ended());
        listeners.on(completed());
        listeners.on(requested());
        listeners.on(ended());
        listeners.on(completed());

        assertThat(handled).containsExactly(requested(), ended(), completed());
    }

    @Test
    @Tag("REPORT-10")
    void aSuspensionIsHandedToItsHandlerOnce() {
        ProviderSuspendedIE suspended = new ProviderSuspendedIE("e-8", AT, "kemas-home", "Two no-shows");
        ProviderEventListeners listeners = listeners();

        listeners.on(suspended);
        listeners.on(suspended);

        assertThat(handled).containsExactly(suspended);
    }

    @Test
    @Tag("REPORT-10")
    void aLiftedSuspensionIsHandedToItsHandlerOnce() {
        ProviderSuspensionLiftedIE lifted = new ProviderSuspensionLiftedIE("e-9", AT, "kemas-home");
        ProviderEventListeners listeners = listeners();

        listeners.on(lifted);
        listeners.on(lifted);

        assertThat(handled).containsExactly(lifted);
    }
}
