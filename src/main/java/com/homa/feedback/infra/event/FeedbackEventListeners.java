package com.homa.feedback.infra.event;

import com.homa.feedback.usecase.port.in.CustomerDataErasedIEHandler;
import com.homa.feedback.usecase.port.in.ReservationCompletedIEHandler;
import com.homa.ie.events.CustomerDataErasedIE;
import com.homa.ie.events.ReservationCompletedIE;
import com.homa.shared.outbox.ProcessedMessageStore;
import org.springframework.context.event.EventListener;

/**
 * Hands the events Feedback listens to, once each, to their handlers. The check that an event was not handled yet is made
 * in the handler's transaction, so a replay changes nothing and a failure is tried again.
 */
public class FeedbackEventListeners {

    private final ProcessedMessageStore processed;
    private final ReservationCompletedIEHandler reservationCompleted;
    private final CustomerDataErasedIEHandler customerDataErased;

    public FeedbackEventListeners(
            ProcessedMessageStore processed,
            ReservationCompletedIEHandler reservationCompleted,
            CustomerDataErasedIEHandler customerDataErased) {
        this.processed = processed;
        this.reservationCompleted = reservationCompleted;
        this.customerDataErased = customerDataErased;
    }

    @EventListener
    public void on(ReservationCompletedIE event) {
        if (processed.firstTime(event.eventId(), "feedback:ReservationCompletedIE")) {
            reservationCompleted.handle(event);
        }
    }

    @EventListener
    public void on(CustomerDataErasedIE event) {
        if (processed.firstTime(event.eventId(), "feedback:CustomerDataErasedIE")) {
            customerDataErased.handle(event);
        }
    }
}
