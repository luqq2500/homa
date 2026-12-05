package com.homa.payment.usecase.ie;

import com.homa.ie.events.ReservationEndedIE;
import com.homa.payment.domain.Payment;
import com.homa.payment.domain.Payout;
import com.homa.payment.domain.ProviderId;
import com.homa.payment.domain.ReservationId;
import com.homa.payment.usecase.port.in.ReservationEndedIEHandler;
import com.homa.payment.usecase.port.out.PaymentRepository;
import com.homa.payment.usecase.port.out.PayoutRepository;
import com.homa.payment.usecase.port.out.RefundSender;

/**
 * Carries out the money outcome of a reservation that ended without being completed: the customer's refund is sent at
 * once (RES-17, HANDLE-1, CHANGE-2, CHANGE-7), and what the provider earns, such as a late cancellation fee, waits for the
 * Protection Window to end like a job's payout (PAID-4).
 */
public final class ExecuteMoneyOutcome implements ReservationEndedIEHandler {

    private final HeldPaymentRefund refund;
    private final PayoutRepository payouts;

    public ExecuteMoneyOutcome(PaymentRepository payments, RefundSender refunds, PayoutRepository payouts) {
        this.refund = new HeldPaymentRefund(payments, refunds);
        this.payouts = payouts;
    }

    @Override
    public void handle(ReservationEndedIE event) {
        Payment payment = refund.ofCheckout(event.reservationId());
        if (event.customerRefund().sen() > 0) {
            refund.refund(payment, event.customerRefund());
        }
        if (event.providerEarning().sen() > 0) {
            waitToPayTheProvider(event);
        }
    }

    private void waitToPayTheProvider(ReservationEndedIE event) {
        ReservationId reservation = new ReservationId(event.reservationId());
        if (payouts.find(reservation).isEmpty()) {
            payouts.save(Payout.waitingFor(
                    reservation, new ProviderId(event.providerId()), event.providerEarning(), event.protectionWindowEnd()));
        }
    }
}
