package com.homa.payment.usecase.ie;

import com.homa.ie.events.ReservationEndedIE;
import com.homa.payment.domain.Payment;
import com.homa.payment.usecase.exception.RefundNotInFull;
import com.homa.payment.usecase.port.in.ReservationEndedIEHandler;
import com.homa.payment.usecase.port.out.PaymentRepository;
import com.homa.payment.usecase.port.out.RefundSender;

/**
 * Carries out the money outcome of a reservation that ended without being completed: the customer is refunded in full
 * (RES-17, HANDLE-1, CHANGE-2). A refund of less than the whole payment is not carried out yet.
 */
public final class ExecuteMoneyOutcome implements ReservationEndedIEHandler {

    private final HeldPaymentRefund refund;

    public ExecuteMoneyOutcome(PaymentRepository payments, RefundSender refunds) {
        this.refund = new HeldPaymentRefund(payments, refunds);
    }

    @Override
    public void handle(ReservationEndedIE event) {
        Payment payment = refund.ofCheckout(event.reservationId());
        if (!event.customerRefund().equals(payment.amount())) {
            throw new RefundNotInFull(
                    "Reservation " + event.reservationId() + " ended with a refund of " + event.customerRefund()
                            + " of " + payment.amount() + ", and only a full refund can be carried out");
        }
        refund.refundInFull(payment);
    }
}
