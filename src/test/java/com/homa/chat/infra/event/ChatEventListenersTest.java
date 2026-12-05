package com.homa.chat.infra.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.ie.events.CustomerProfileChangedIE;
import com.homa.ie.events.ProviderTermsChangedIE;
import com.homa.ie.events.ReservationEndedIE;
import com.homa.ie.events.ReservationRequestedIE;
import com.homa.ie.events.CustomerDataErasedIE;
import com.homa.ie.events.ReportOpenedIE;
import com.homa.ie.events.ReportResolvedIE;
import com.homa.ie.port.IntegrationEvent;
import com.homa.kernel.Money;
import com.homa.shared.outbox.ProcessedMessageStore;
import com.homa.testsupport.PostgresTestDatabase;
import com.homa.testsupport.SettableClock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Each event Chat listens to reaches its handler once, and one that fails is handled again. */
class ChatEventListenersTest {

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

    private ChatEventListeners listeners() {
        return new ChatEventListeners(
                processed, handled::add, handled::add, handled::add, handled::add, handled::add, handled::add, handled::add);
    }

    private static ReservationRequestedIE requested() {
        return new ReservationRequestedIE("e-1", AT, "reservation-1", "aisyah-1", "GOOGLE:google-customer", "kemas-home",
                "GOOGLE:google-provider", AT, AT, AT);
    }

    private static ReservationEndedIE ended() {
        return new ReservationEndedIE(
                "e-2", AT, "reservation-1", "aisyah-1", "kemas-home", "CANCELLED", "CUSTOMER_CANCELLED",
                Money.ofRinggit(220), Money.ofSen(0), AT, true);
    }

    private static CustomerProfileChangedIE customer() {
        return new CustomerProfileChangedIE("e-3", AT, "aisyah-1", "GOOGLE:google-aisyah", "12 Jalan Salak", "Salak Tinggi", "Guard");
    }

    private static ProviderTermsChangedIE provider() {
        return new ProviderTermsChangedIE(
                "e-4", AT, "kemas-home", "GOOGLE:google-azman", true, Set.of(), Set.of(), Set.of(), Money.ofRinggit(25),
                Money.ofRinggit(20), "REQUEST", 60, 30, 1, 60, List.of(), 2);
    }

    @Test
    @Tag("CHAT-2")
    void aRequestedReservationIsHandedToItsHandlerOnce() {
        ChatEventListeners listeners = listeners();

        listeners.on(requested());
        listeners.on(requested());

        assertThat(handled).containsExactly(requested());
    }

    @Test
    @Tag("CHAT-5")
    void anEndedReservationIsHandedToItsHandlerOnce() {
        ChatEventListeners listeners = listeners();

        listeners.on(ended());
        listeners.on(ended());

        assertThat(handled).containsExactly(ended());
    }

    @Test
    @Tag("CHAT-1")
    void aCustomerProfileIsHandedToItsHandlerOnce() {
        ChatEventListeners listeners = listeners();

        listeners.on(customer());
        listeners.on(customer());

        assertThat(handled).containsExactly(customer());
    }

    @Test
    @Tag("CHAT-1")
    void aProviderAnnouncementIsHandedToItsHandlerOnce() {
        ChatEventListeners listeners = listeners();

        listeners.on(provider());
        listeners.on(provider());

        assertThat(handled).containsExactly(provider());
    }

    @Test
    @Tag("CHAT-5")
    void aHandlerThatFailsIsNotRememberedSoTheEventIsHandledAgain() {
        ChatEventListeners failing = new ChatEventListeners(processed, handled::add, event -> {
            throw new IllegalStateException("The chat is not opened yet");
        }, handled::add, handled::add, handled::add, handled::add, handled::add);

        assertThatThrownBy(() -> transaction.executeWithoutResult(status -> failing.on(ended())))
                .isInstanceOf(IllegalStateException.class);
        listeners().on(ended());

        assertThat(handled).containsExactly(ended());
    }

    @Test
    @Tag("CHAT-1")
    @Tag("CHAT-2")
    @Tag("CHAT-5")
    void listenerDeliversEachEventToItsHandler() {
        ChatEventListeners listeners = listeners();

        listeners.on(requested());
        listeners.on(ended());
        listeners.on(customer());
        listeners.on(provider());

        assertThat(handled).containsExactly(requested(), ended(), customer(), provider());
    }

    @Test
    @Tag("CHAT-1")
    @Tag("CHAT-2")
    @Tag("CHAT-5")
    void replayedEventIsIgnoredByEveryHandler() {
        ChatEventListeners listeners = listeners();

        listeners.on(requested());
        listeners.on(ended());
        listeners.on(customer());
        listeners.on(provider());
        listeners.on(requested());
        listeners.on(ended());
        listeners.on(customer());
        listeners.on(provider());

        assertThat(handled).containsExactly(requested(), ended(), customer(), provider());
    }

    @Test
    void anOpenReportIsHandedToItsHandlerOnce() {
        ReportOpenedIE opened = new ReportOpenedIE("e-10", AT, "report-1", "reservation-1");

        listeners().on(opened);
        listeners().on(opened);

        assertThat(handled).containsExactly(opened);
    }

    @Test
    void aResolvedReportIsHandedToItsHandlerOnce() {
        ReportResolvedIE resolved = new ReportResolvedIE("e-11", AT, "report-1", "reservation-1");

        listeners().on(resolved);
        listeners().on(resolved);

        assertThat(handled).containsExactly(resolved);
    }

    @Test
    void aDeletedCustomerIsHandedToItsHandlerOnce() {
        CustomerDataErasedIE erased = new CustomerDataErasedIE("e-12", AT, "aisyah-1");

        listeners().on(erased);
        listeners().on(erased);

        assertThat(handled).containsExactly(erased);
    }
}
