package com.homa.payment.usecase.ie;

import com.homa.ie.events.ReservationEndedIE;
import com.homa.payment.domain.Payment;
import com.homa.payment.domain.Payout;
import com.homa.payment.domain.Refund;
import com.homa.payment.usecase.RefundIssuer;
import com.homa.payment.usecase.port.in.ReservationEndedIEHandler;
import com.homa.payment.usecase.port.out.PaymentRepository;
import com.homa.payment.usecase.port.out.PayoutRepository;
import java.util.UUID;

/** Sends the refund at once (CNL-7) and owes the provider any fee, paid out like a reservation's payout (RES-25). */
public final class HandleReservationEndedIE implements ReservationEndedIEHandler {

    private final PaymentRepository payments;
    private final PayoutRepository payouts;
    private final RefundIssuer refunds;

    public HandleReservationEndedIE(PaymentRepository payments, PayoutRepository payouts, RefundIssuer refunds) {
        this.payments = payments;
        this.payouts = payouts;
        this.refunds = refunds;
    }

    @Override
    public void handle(ReservationEndedIE event) {
        // A reservation that was Completed and then cancelled by a confirmed Provider No Show earns nothing (RPT-7).
        payouts.ofReservation(event.reservationId()).stream()
                .filter(p -> p.status() == Payout.Status.WAITING)
                .forEach(p -> payouts.save(p.voided()));
        payments.find(event.reservationId()).ifPresent(payment -> {
            Payment.Charge held = payment.heldCharge().orElse(null);
            if (held == null) {
                return;
            }
            if (event.refundToCustomer().sen() > 0) {
                refunds.issue(payment, held, event.refundToCustomer(), Refund.Reason.RESERVATION_ENDED);
            }
            if (event.earnedByProvider().sen() > 0) {
                payouts.save(Payout.waiting(UUID.randomUUID().toString(), event.reservationId(), event.providerId(), Payout.Kind.FEE,
                        event.earnedByProvider(), payment.platformFeeBasisPoints(), event.protectionWindowEnd()));
            }
        });
    }
}
