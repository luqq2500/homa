package com.homa.reservation.infra.event;

import com.homa.ie.events.CustomerDataErasedIE;
import com.homa.ie.events.CustomerProfileChangedIE;
import com.homa.ie.events.NoShowConfirmedIE;
import com.homa.ie.events.PaymentConfirmedIE;
import com.homa.ie.events.ProviderCalendarSyncedIE;
import com.homa.ie.events.ProviderSuspendedIE;
import com.homa.ie.events.ProviderTermsChangedIE;
import com.homa.ie.events.ReportOpenedIE;
import com.homa.ie.events.ReportResolvedIE;
import com.homa.reservation.usecase.port.in.CustomerDataErasedIEHandler;
import com.homa.reservation.usecase.port.in.CustomerProfileChangedIEHandler;
import com.homa.reservation.usecase.port.in.NoShowConfirmedIEHandler;
import com.homa.reservation.usecase.port.in.PaymentConfirmedIEHandler;
import com.homa.reservation.usecase.port.in.ProviderCalendarSyncedIEHandler;
import com.homa.reservation.usecase.port.in.ProviderSuspendedIEHandler;
import com.homa.reservation.usecase.port.in.ProviderTermsChangedIEHandler;
import com.homa.reservation.usecase.port.in.ReportOpenedIEHandler;
import com.homa.reservation.usecase.port.in.ReportResolvedIEHandler;
import com.homa.shared.outbox.ProcessedMessageStore;
import org.springframework.context.event.EventListener;

/**
 * Hands the events Reservation listens to, once each, to their handlers. The check that an event was not handled yet is
 * made in the handler's transaction, so a replay changes nothing and a failure is tried again.
 */
public class ReservationEventListeners {

    private final ProcessedMessageStore processed;
    private final PaymentConfirmedIEHandler paymentConfirmed;
    private final ProviderTermsChangedIEHandler providerTermsChanged;
    private final ProviderCalendarSyncedIEHandler calendarSynced;
    private final CustomerProfileChangedIEHandler customerProfileChanged;
    private final NoShowConfirmedIEHandler noShowConfirmed;
    private final ProviderSuspendedIEHandler providerSuspended;
    private final ReportOpenedIEHandler reportOpened;
    private final ReportResolvedIEHandler reportResolved;
    private final CustomerDataErasedIEHandler customerDataErased;

    public ReservationEventListeners(
            ProcessedMessageStore processed,
            PaymentConfirmedIEHandler paymentConfirmed,
            ProviderTermsChangedIEHandler providerTermsChanged,
            ProviderCalendarSyncedIEHandler calendarSynced,
            CustomerProfileChangedIEHandler customerProfileChanged,
            NoShowConfirmedIEHandler noShowConfirmed,
            ProviderSuspendedIEHandler providerSuspended,
            ReportOpenedIEHandler reportOpened,
            ReportResolvedIEHandler reportResolved,
            CustomerDataErasedIEHandler customerDataErased) {
        this.processed = processed;
        this.paymentConfirmed = paymentConfirmed;
        this.providerTermsChanged = providerTermsChanged;
        this.calendarSynced = calendarSynced;
        this.customerProfileChanged = customerProfileChanged;
        this.noShowConfirmed = noShowConfirmed;
        this.providerSuspended = providerSuspended;
        this.reportOpened = reportOpened;
        this.reportResolved = reportResolved;
        this.customerDataErased = customerDataErased;
    }

    @EventListener
    public void on(PaymentConfirmedIE event) {
        if (processed.firstTime(event.eventId(), "reservation:PaymentConfirmedIE")) {
            paymentConfirmed.handle(event);
        }
    }

    @EventListener
    public void on(ProviderTermsChangedIE event) {
        if (processed.firstTime(event.eventId(), "reservation:ProviderTermsChangedIE")) {
            providerTermsChanged.handle(event);
        }
    }

    @EventListener
    public void on(ProviderCalendarSyncedIE event) {
        if (processed.firstTime(event.eventId(), "reservation:ProviderCalendarSyncedIE")) {
            calendarSynced.handle(event);
        }
    }

    @EventListener
    public void on(CustomerProfileChangedIE event) {
        if (processed.firstTime(event.eventId(), "reservation:CustomerProfileChangedIE")) {
            customerProfileChanged.handle(event);
        }
    }

    @EventListener
    public void on(NoShowConfirmedIE event) {
        if (processed.firstTime(event.eventId(), "reservation:NoShowConfirmedIE")) {
            noShowConfirmed.handle(event);
        }
    }

    @EventListener
    public void on(ProviderSuspendedIE event) {
        if (processed.firstTime(event.eventId(), "reservation:ProviderSuspendedIE")) {
            providerSuspended.handle(event);
        }
    }

    @EventListener
    public void on(ReportOpenedIE event) {
        if (processed.firstTime(event.eventId(), "reservation:ReportOpenedIE")) {
            reportOpened.handle(event);
        }
    }

    @EventListener
    public void on(ReportResolvedIE event) {
        if (processed.firstTime(event.eventId(), "reservation:ReportResolvedIE")) {
            reportResolved.handle(event);
        }
    }

    @EventListener
    public void on(CustomerDataErasedIE event) {
        if (processed.firstTime(event.eventId(), "reservation:CustomerDataErasedIE")) {
            customerDataErased.handle(event);
        }
    }
}
