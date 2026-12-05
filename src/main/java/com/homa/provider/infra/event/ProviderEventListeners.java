package com.homa.provider.infra.event;

import com.homa.ie.events.ReservationCompletedIE;
import com.homa.ie.events.ReservationEndedIE;
import com.homa.ie.events.ReservationRequestedIE;
import com.homa.provider.usecase.port.in.ReservationCompletedIEHandler;
import com.homa.provider.usecase.port.in.ReservationEndedIEHandler;
import com.homa.provider.usecase.port.in.ReservationRequestedIEHandler;
import com.homa.shared.outbox.ProcessedMessageStore;
import org.springframework.context.event.EventListener;

/**
 * Hands the events Provider listens to, once each, to their handlers. The check that an event was not handled yet is made
 * in the handler's transaction, so a replay changes nothing.
 */
public class ProviderEventListeners {

    private final ProcessedMessageStore processed;
    private final ReservationRequestedIEHandler reservationRequested;
    private final ReservationEndedIEHandler reservationEnded;
    private final ReservationCompletedIEHandler reservationCompleted;

    public ProviderEventListeners(
            ProcessedMessageStore processed,
            ReservationRequestedIEHandler reservationRequested,
            ReservationEndedIEHandler reservationEnded,
            ReservationCompletedIEHandler reservationCompleted) {
        this.processed = processed;
        this.reservationRequested = reservationRequested;
        this.reservationEnded = reservationEnded;
        this.reservationCompleted = reservationCompleted;
    }

    @EventListener
    public void on(ReservationRequestedIE event) {
        if (processed.firstTime(event.eventId(), "provider:ReservationRequestedIE")) {
            reservationRequested.handle(event);
        }
    }

    @EventListener
    public void on(ReservationEndedIE event) {
        if (processed.firstTime(event.eventId(), "provider:ReservationEndedIE")) {
            reservationEnded.handle(event);
        }
    }

    @EventListener
    public void on(ReservationCompletedIE event) {
        if (processed.firstTime(event.eventId(), "provider:ReservationCompletedIE")) {
            reservationCompleted.handle(event);
        }
    }
}
