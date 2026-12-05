package com.homa.payment.infra.event;

import com.homa.ie.events.CheckoutRejectedIE;
import com.homa.ie.events.CheckoutStartedIE;
import com.homa.ie.events.ReservationEndedIE;
import com.homa.payment.usecase.port.in.CheckoutRejectedIEHandler;
import com.homa.payment.usecase.port.in.CheckoutStartedIEHandler;
import com.homa.payment.usecase.port.in.ReservationEndedIEHandler;
import com.homa.shared.outbox.ProcessedMessageStore;
import org.springframework.context.event.EventListener;

/**
 * Hands the events Payment listens to, once each, to their handlers. The check that an event was not handled yet is
 * made in the handler's transaction, so a replay changes nothing and a failure, such as a refund the payment provider
 * did not take, is tried again.
 */
public class PaymentEventListeners {

    private final ProcessedMessageStore processed;
    private final CheckoutStartedIEHandler checkoutStarted;
    private final CheckoutRejectedIEHandler checkoutRejected;
    private final ReservationEndedIEHandler reservationEnded;

    public PaymentEventListeners(
            ProcessedMessageStore processed,
            CheckoutStartedIEHandler checkoutStarted,
            CheckoutRejectedIEHandler checkoutRejected,
            ReservationEndedIEHandler reservationEnded) {
        this.processed = processed;
        this.checkoutStarted = checkoutStarted;
        this.checkoutRejected = checkoutRejected;
        this.reservationEnded = reservationEnded;
    }

    @EventListener
    public void on(CheckoutStartedIE event) {
        if (processed.firstTime(event.eventId(), "payment:CheckoutStartedIE")) {
            checkoutStarted.handle(event);
        }
    }

    @EventListener
    public void on(CheckoutRejectedIE event) {
        if (processed.firstTime(event.eventId(), "payment:CheckoutRejectedIE")) {
            checkoutRejected.handle(event);
        }
    }

    @EventListener
    public void on(ReservationEndedIE event) {
        if (processed.firstTime(event.eventId(), "payment:ReservationEndedIE")) {
            reservationEnded.handle(event);
        }
    }
}
