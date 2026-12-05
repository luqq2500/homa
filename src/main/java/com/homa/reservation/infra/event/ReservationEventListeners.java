package com.homa.reservation.infra.event;

import com.homa.ie.events.CustomerProfileChangedIE;
import com.homa.ie.events.PaymentConfirmedIE;
import com.homa.ie.events.ProviderCalendarSyncedIE;
import com.homa.ie.events.ProviderTermsChangedIE;
import com.homa.reservation.usecase.port.in.CustomerProfileChangedIEHandler;
import com.homa.reservation.usecase.port.in.PaymentConfirmedIEHandler;
import com.homa.reservation.usecase.port.in.ProviderCalendarSyncedIEHandler;
import com.homa.reservation.usecase.port.in.ProviderTermsChangedIEHandler;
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

    public ReservationEventListeners(
            ProcessedMessageStore processed,
            PaymentConfirmedIEHandler paymentConfirmed,
            ProviderTermsChangedIEHandler providerTermsChanged,
            ProviderCalendarSyncedIEHandler calendarSynced,
            CustomerProfileChangedIEHandler customerProfileChanged) {
        this.processed = processed;
        this.paymentConfirmed = paymentConfirmed;
        this.providerTermsChanged = providerTermsChanged;
        this.calendarSynced = calendarSynced;
        this.customerProfileChanged = customerProfileChanged;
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
}
