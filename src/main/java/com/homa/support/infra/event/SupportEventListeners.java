package com.homa.support.infra.event;

import com.homa.ie.events.ReservationEndedIE;
import com.homa.ie.events.ReservationRequestedIE;
import com.homa.shared.outbox.ProcessedMessageStore;
import com.homa.support.usecase.port.in.ReservationEndedIEHandler;
import com.homa.support.usecase.port.in.ReservationRequestedIEHandler;
import org.springframework.context.event.EventListener;

/**
 * Hands the events Support listens to, once each, to their handlers. The check that an event was not handled yet is made
 * in the handler's transaction, so a replay changes nothing and a failure is tried again.
 */
public class SupportEventListeners {

    private final ProcessedMessageStore processed;
    private final ReservationRequestedIEHandler reservationRequested;
    private final ReservationEndedIEHandler reservationEnded;

    public SupportEventListeners(
            ProcessedMessageStore processed,
            ReservationRequestedIEHandler reservationRequested,
            ReservationEndedIEHandler reservationEnded) {
        this.processed = processed;
        this.reservationRequested = reservationRequested;
        this.reservationEnded = reservationEnded;
    }

    @EventListener
    public void on(ReservationRequestedIE event) {
        if (processed.firstTime(event.eventId(), "support:ReservationRequestedIE")) {
            reservationRequested.handle(event);
        }
    }

    @EventListener
    public void on(ReservationEndedIE event) {
        if (processed.firstTime(event.eventId(), "support:ReservationEndedIE")) {
            reservationEnded.handle(event);
        }
    }
}
