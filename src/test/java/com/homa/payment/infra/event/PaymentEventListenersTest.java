package com.homa.payment.infra.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.ie.events.CheckoutRejectedIE;
import com.homa.ie.events.CheckoutStartedIE;
import com.homa.ie.events.PayoutAccountChangedIE;
import com.homa.ie.events.ReportOpenedIE;
import com.homa.ie.events.ReportResolvedIE;
import com.homa.ie.events.ReservationCompletedIE;
import com.homa.ie.events.ReservationEndedIE;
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

class PaymentEventListenersTest {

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

    private PaymentEventListeners listeners() {
        return new PaymentEventListeners(
                processed, handled::add, handled::add, handled::add, handled::add, handled::add, handled::add, handled::add);
    }

    private static CheckoutStartedIE checkout() {
        return new CheckoutStartedIE("e-1", AT, "checkout-1", "aisyah-1", "GOOGLE:google-aisyah", Money.ofRinggit(220));
    }

    private static CheckoutRejectedIE rejected() {
        return new CheckoutRejectedIE("e-2", AT, "checkout-1", "SLOT_TAKEN");
    }

    private static ReservationEndedIE ended() {
        return new ReservationEndedIE(
                "e-3", AT, "checkout-1", "aisyah-1", "kemas-home", "DECLINED", null, Money.ofRinggit(220), Money.ofSen(0), AT, true);
    }

    private static ReservationCompletedIE completed() {
        return new ReservationCompletedIE(
                "e-4", AT, "checkout-1", "aisyah-1", "GOOGLE:google-customer", "kemas-home", "GOOGLE:google-provider",
                Money.ofRinggit(220), AT.plusSeconds(3_600));
    }

    private static PayoutAccountChangedIE accountChanged() {
        return new PayoutAccountChangedIE("e-5", AT, "kemas-home", "acct_maybank", true);
    }

    @Test
    @Tag("PAID-2")
    void aCompletedJobIsHandedToItsHandlerOnce() {
        PaymentEventListeners listeners = listeners();

        listeners.on(completed());
        listeners.on(completed());

        assertThat(handled).containsExactly(completed());
    }

    @Test
    @Tag("SETUP-7")
    void aChangedPayoutAccountIsHandedToItsHandlerOnce() {
        PaymentEventListeners listeners = listeners();

        listeners.on(accountChanged());
        listeners.on(accountChanged());

        assertThat(handled).containsExactly(accountChanged());
    }

    @Test
    @Tag("PAID-1")
    void aStartedCheckoutIsHandedToItsHandlerOnce() {
        PaymentEventListeners listeners = listeners();

        listeners.on(checkout());
        listeners.on(checkout());

        assertThat(handled).containsExactly(checkout());
    }

    @Test
    @Tag("RES-12")
    void aRejectedCheckoutIsHandedToItsHandlerOnce() {
        PaymentEventListeners listeners = listeners();

        listeners.on(rejected());
        listeners.on(rejected());

        assertThat(handled).containsExactly(rejected());
    }

    @Test
    @Tag("RES-17")
    void anEndedReservationIsHandedToItsHandlerOnce() {
        PaymentEventListeners listeners = listeners();

        listeners.on(ended());
        listeners.on(ended());

        assertThat(handled).containsExactly(ended());
    }

    @Test
    @Tag("RES-12")
    void aRefundThatFailsIsNotRememberedSoTheEventIsHandledAgain() {
        PaymentEventListeners failing = new PaymentEventListeners(processed, handled::add, event -> {
            throw new IllegalStateException("The gateway is down");
        }, handled::add, handled::add, handled::add, handled::add, handled::add);

        assertThatThrownBy(() -> transaction.executeWithoutResult(status -> failing.on(rejected())))
                .isInstanceOf(IllegalStateException.class);
        listeners().on(rejected());

        assertThat(handled).containsExactly(rejected());
    }

    @Test
    @Tag("PAID-1")
    @Tag("PAID-2")
    @Tag("RES-12")
    @Tag("RES-17")
    @Tag("SETUP-7")
    void listenerDeliversEachEventToItsHandler() {
        PaymentEventListeners listeners = listeners();

        listeners.on(checkout());
        listeners.on(rejected());
        listeners.on(ended());
        listeners.on(completed());
        listeners.on(accountChanged());

        assertThat(handled).containsExactly(checkout(), rejected(), ended(), completed(), accountChanged());
    }

    @Test
    @Tag("PAID-1")
    @Tag("PAID-2")
    @Tag("RES-12")
    @Tag("RES-17")
    @Tag("SETUP-7")
    void replayedEventIsIgnoredByEveryHandler() {
        PaymentEventListeners listeners = listeners();

        listeners.on(checkout());
        listeners.on(rejected());
        listeners.on(ended());
        listeners.on(completed());
        listeners.on(accountChanged());
        listeners.on(checkout());
        listeners.on(rejected());
        listeners.on(ended());
        listeners.on(completed());
        listeners.on(accountChanged());

        assertThat(handled).containsExactly(checkout(), rejected(), ended(), completed(), accountChanged());
    }

    @Test
    @Tag("PAID-2")
    void anOpenedReportIsHandedToItsHandlerOnce() {
        ReportOpenedIE opened = new ReportOpenedIE("e-9", AT, "report-1", "checkout-1");
        PaymentEventListeners listeners = listeners();

        listeners.on(opened);
        listeners.on(opened);

        assertThat(handled).containsExactly(opened);
    }

    @Test
    @Tag("PAID-2")
    void aResolvedReportIsHandedToItsHandlerOnce() {
        ReportResolvedIE resolved = new ReportResolvedIE("e-10", AT, "report-1", "checkout-1");
        PaymentEventListeners listeners = listeners();

        listeners.on(resolved);
        listeners.on(resolved);

        assertThat(handled).containsExactly(resolved);
    }
}
