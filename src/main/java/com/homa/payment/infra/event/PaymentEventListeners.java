package com.homa.payment.infra.event;

import com.homa.ie.events.CheckoutRejectedIE;
import com.homa.ie.events.CheckoutStartedIE;
import com.homa.ie.events.PayoutAccountChangedIE;
import com.homa.ie.events.ReportOpenedIE;
import com.homa.ie.events.ReportResolvedIE;
import com.homa.ie.events.ReservationCompletedIE;
import com.homa.ie.events.ReservationEndedIE;
import com.homa.payment.usecase.port.in.CheckoutRejectedIEHandler;
import com.homa.payment.usecase.port.in.CheckoutStartedIEHandler;
import com.homa.payment.usecase.port.in.PayoutAccountChangedIEHandler;
import com.homa.payment.usecase.port.in.ReportOpenedIEHandler;
import com.homa.payment.usecase.port.in.ReportResolvedIEHandler;
import com.homa.payment.usecase.port.in.ReservationCompletedIEHandler;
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
    private final ReservationCompletedIEHandler reservationCompleted;
    private final PayoutAccountChangedIEHandler payoutAccountChanged;
    private final ReportOpenedIEHandler reportOpened;
    private final ReportResolvedIEHandler reportResolved;

    public PaymentEventListeners(
            ProcessedMessageStore processed,
            CheckoutStartedIEHandler checkoutStarted,
            CheckoutRejectedIEHandler checkoutRejected,
            ReservationEndedIEHandler reservationEnded,
            ReservationCompletedIEHandler reservationCompleted,
            PayoutAccountChangedIEHandler payoutAccountChanged,
            ReportOpenedIEHandler reportOpened,
            ReportResolvedIEHandler reportResolved) {
        this.processed = processed;
        this.checkoutStarted = checkoutStarted;
        this.checkoutRejected = checkoutRejected;
        this.reservationEnded = reservationEnded;
        this.reservationCompleted = reservationCompleted;
        this.payoutAccountChanged = payoutAccountChanged;
        this.reportOpened = reportOpened;
        this.reportResolved = reportResolved;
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

    @EventListener
    public void on(ReservationCompletedIE event) {
        if (processed.firstTime(event.eventId(), "payment:ReservationCompletedIE")) {
            reservationCompleted.handle(event);
        }
    }

    @EventListener
    public void on(PayoutAccountChangedIE event) {
        if (processed.firstTime(event.eventId(), "payment:PayoutAccountChangedIE")) {
            payoutAccountChanged.handle(event);
        }
    }

    @EventListener
    public void on(ReportOpenedIE event) {
        if (processed.firstTime(event.eventId(), "payment:ReportOpenedIE")) {
            reportOpened.handle(event);
        }
    }

    @EventListener
    public void on(ReportResolvedIE event) {
        if (processed.firstTime(event.eventId(), "payment:ReportResolvedIE")) {
            reportResolved.handle(event);
        }
    }
}
