package com.homa.chat.infra.event;

import com.homa.chat.usecase.port.in.CustomerDataErasedIEHandler;
import com.homa.chat.usecase.port.in.CustomerProfileChangedIEHandler;
import com.homa.chat.usecase.port.in.ProviderTermsChangedIEHandler;
import com.homa.chat.usecase.port.in.ReportOpenedIEHandler;
import com.homa.chat.usecase.port.in.ReportResolvedIEHandler;
import com.homa.chat.usecase.port.in.ReservationEndedIEHandler;
import com.homa.chat.usecase.port.in.ReservationRequestedIEHandler;
import com.homa.ie.events.CustomerDataErasedIE;
import com.homa.ie.events.CustomerProfileChangedIE;
import com.homa.ie.events.ProviderTermsChangedIE;
import com.homa.ie.events.ReportOpenedIE;
import com.homa.ie.events.ReportResolvedIE;
import com.homa.ie.events.ReservationEndedIE;
import com.homa.ie.events.ReservationRequestedIE;
import com.homa.shared.outbox.ProcessedMessageStore;
import org.springframework.context.event.EventListener;

/**
 * Hands the events Chat listens to, once each, to their handlers. The check that an event was not handled yet is made in
 * the handler's transaction, so a replay changes nothing and a failure is tried again.
 */
public class ChatEventListeners {

    private final ProcessedMessageStore processed;
    private final ReservationRequestedIEHandler reservationRequested;
    private final ReservationEndedIEHandler reservationEnded;
    private final CustomerProfileChangedIEHandler customerProfileChanged;
    private final ProviderTermsChangedIEHandler providerTermsChanged;
    private final ReportOpenedIEHandler reportOpened;
    private final ReportResolvedIEHandler reportResolved;
    private final CustomerDataErasedIEHandler customerDataErased;

    public ChatEventListeners(
            ProcessedMessageStore processed,
            ReservationRequestedIEHandler reservationRequested,
            ReservationEndedIEHandler reservationEnded,
            CustomerProfileChangedIEHandler customerProfileChanged,
            ProviderTermsChangedIEHandler providerTermsChanged,
            ReportOpenedIEHandler reportOpened,
            ReportResolvedIEHandler reportResolved,
            CustomerDataErasedIEHandler customerDataErased) {
        this.processed = processed;
        this.reservationRequested = reservationRequested;
        this.reservationEnded = reservationEnded;
        this.customerProfileChanged = customerProfileChanged;
        this.providerTermsChanged = providerTermsChanged;
        this.reportOpened = reportOpened;
        this.reportResolved = reportResolved;
        this.customerDataErased = customerDataErased;
    }

    @EventListener
    public void on(ReservationRequestedIE event) {
        if (processed.firstTime(event.eventId(), "chat:ReservationRequestedIE")) {
            reservationRequested.handle(event);
        }
    }

    @EventListener
    public void on(ReservationEndedIE event) {
        if (processed.firstTime(event.eventId(), "chat:ReservationEndedIE")) {
            reservationEnded.handle(event);
        }
    }

    @EventListener
    public void on(CustomerProfileChangedIE event) {
        if (processed.firstTime(event.eventId(), "chat:CustomerProfileChangedIE")) {
            customerProfileChanged.handle(event);
        }
    }

    @EventListener
    public void on(ProviderTermsChangedIE event) {
        if (processed.firstTime(event.eventId(), "chat:ProviderTermsChangedIE")) {
            providerTermsChanged.handle(event);
        }
    }

    @EventListener
    public void on(ReportOpenedIE event) {
        if (processed.firstTime(event.eventId(), "chat:ReportOpenedIE")) {
            reportOpened.handle(event);
        }
    }

    @EventListener
    public void on(ReportResolvedIE event) {
        if (processed.firstTime(event.eventId(), "chat:ReportResolvedIE")) {
            reportResolved.handle(event);
        }
    }

    @EventListener
    public void on(CustomerDataErasedIE event) {
        if (processed.firstTime(event.eventId(), "chat:CustomerDataErasedIE")) {
            customerDataErased.handle(event);
        }
    }
}
