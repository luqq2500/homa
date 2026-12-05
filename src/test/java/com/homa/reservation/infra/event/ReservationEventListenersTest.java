package com.homa.reservation.infra.event;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.ie.events.CustomerDataErasedIE;
import com.homa.ie.events.CustomerProfileChangedIE;
import com.homa.ie.events.ReportOpenedIE;
import com.homa.ie.events.ReportResolvedIE;
import com.homa.ie.events.NoShowConfirmedIE;
import com.homa.ie.events.PaymentConfirmedIE;
import com.homa.ie.events.ProviderSuspendedIE;
import com.homa.ie.events.ProviderCalendarSyncedIE;
import com.homa.ie.events.ProviderTermsChangedIE;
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

class ReservationEventListenersTest {

    private static final Instant AT = Instant.parse("2026-12-07T12:00:00Z");

    private final List<IntegrationEvent> handled = new ArrayList<>();
    private ReservationEventListeners listeners;
    private TransactionTemplate transaction;

    @BeforeEach
    void freshSchema() {
        DataSource dataSource = PostgresTestDatabase.freshMigratedSchema();
        ProcessedMessageStore processed = new ProcessedMessageStore(JdbcClient.create(dataSource), SettableClock.atStart());
        transaction = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
        listeners = new ReservationEventListeners(
                processed, handled::add, handled::add, handled::add, handled::add, handled::add, handled::add, handled::add,
                handled::add, handled::add);
    }

    private static PaymentConfirmedIE payment() {
        return new PaymentConfirmedIE("e-1", AT, "checkout-1", AT);
    }

    private static ProviderTermsChangedIE terms() {
        return new ProviderTermsChangedIE(
                "e-2",
                AT,
                "kemas-home",
                "GOOGLE:google-azman",
                true,
                Set.of("kitchen cleaning"),
                Set.of(),
                Set.of("Salak Tinggi"),
                Money.ofRinggit(25),
                Money.ofRinggit(20),
                "REQUEST",
                120,
                30,
                1,
                60,
                List.of(),
                2);
    }

    private static ProviderCalendarSyncedIE calendar() {
        return new ProviderCalendarSyncedIE("e-3", AT, "kemas-home", List.of());
    }

    private static CustomerProfileChangedIE profile() {
        return new CustomerProfileChangedIE(
                "e-4", AT, "aisyah-1", "GOOGLE:google-aisyah", "12 Jalan Salak 3", "Salak Tinggi", "Guardhouse");
    }

    @Test
    @Tag("RES-8")
    void aConfirmedPaymentIsHandedToItsHandlerOnce() {
        transaction.executeWithoutResult(status -> {
            listeners.on(payment());
            listeners.on(payment());
        });

        assertThat(handled).containsExactly(payment());
    }

    @Test
    @Tag("RES-9")
    void aProvidersTermsAreHandedToTheirHandlerOnce() {
        listeners.on(terms());
        listeners.on(terms());

        assertThat(handled).containsExactly(terms());
    }

    @Test
    @Tag("RES-10")
    void aProvidersCalendarIsHandedToItsHandlerOnce() {
        listeners.on(calendar());
        listeners.on(calendar());

        assertThat(handled).containsExactly(calendar());
    }

    @Test
    @Tag("RES-1")
    void aCustomersProfileIsHandedToItsHandlerOnce() {
        listeners.on(profile());
        listeners.on(profile());

        assertThat(handled).containsExactly(profile());
    }

    @Test
    @Tag("RES-8")
    void eachKindOfEventIsRememberedAloneSoOneEventIdCanBeUsedByAllOfThem() {
        listeners.on(payment());
        listeners.on(new ProviderCalendarSyncedIE("e-1", AT, "kemas-home", List.of()));
        listeners.on(new CustomerProfileChangedIE("e-1", AT, "aisyah-1", "GOOGLE:google-aisyah", "a", "b", "c"));

        assertThat(handled).hasSize(3);
    }

    @Test
    @Tag("RES-1")
    @Tag("RES-8")
    @Tag("RES-9")
    @Tag("RES-10")
    void listenerDeliversEachEventToItsHandler() {
        transaction.executeWithoutResult(status -> {
            listeners.on(payment());
            listeners.on(terms());
            listeners.on(calendar());
            listeners.on(profile());
        });

        assertThat(handled).containsExactly(payment(), terms(), calendar(), profile());
    }

    @Test
    @Tag("RES-1")
    @Tag("RES-8")
    @Tag("RES-9")
    @Tag("RES-10")
    void replayedEventIsIgnoredByEveryHandler() {
        transaction.executeWithoutResult(status -> {
            listeners.on(payment());
            listeners.on(terms());
            listeners.on(calendar());
            listeners.on(profile());
            listeners.on(payment());
            listeners.on(terms());
            listeners.on(calendar());
            listeners.on(profile());
        });

        assertThat(handled).containsExactly(payment(), terms(), calendar(), profile());
    }

    @Test
    @Tag("REPORT-6")
    void aConfirmedNoShowIsHandedToItsHandlerOnce() {
        NoShowConfirmedIE confirmed = new NoShowConfirmedIE("e-5", AT, "reservation-1", "PROVIDER");

        listeners.on(confirmed);
        listeners.on(confirmed);

        assertThat(handled).containsExactly(confirmed);
    }

    @Test
    @Tag("REPORT-11")
    void aSuspensionIsHandedToItsHandlerOnce() {
        ProviderSuspendedIE suspended = new ProviderSuspendedIE("e-6", AT, "kemas-home", "Two no-shows");

        listeners.on(suspended);
        listeners.on(suspended);

        assertThat(handled).containsExactly(suspended);
    }

    @Test
    void anOpenReportIsHandedToItsHandlerOnce() {
        ReportOpenedIE opened = new ReportOpenedIE("e-10", AT, "report-1", "checkout-1");

        listeners.on(opened);
        listeners.on(opened);

        assertThat(handled).containsExactly(opened);
    }

    @Test
    void aResolvedReportIsHandedToItsHandlerOnce() {
        ReportResolvedIE resolved = new ReportResolvedIE("e-11", AT, "report-1", "checkout-1");

        listeners.on(resolved);
        listeners.on(resolved);

        assertThat(handled).containsExactly(resolved);
    }

    @Test
    void aDeletedCustomerIsHandedToItsHandlerOnce() {
        CustomerDataErasedIE erased = new CustomerDataErasedIE("e-12", AT, "aisyah-1");

        listeners.on(erased);
        listeners.on(erased);

        assertThat(handled).containsExactly(erased);
    }
}
