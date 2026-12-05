package com.homa.payment.usecase.ie;

import com.homa.kernel.Money;
import com.homa.payment.domain.CheckoutId;
import com.homa.payment.domain.LedgerEntry;
import com.homa.payment.domain.Payment;
import com.homa.payment.domain.Refund;
import com.homa.payment.domain.ReservationId;
import com.homa.payment.usecase.exception.PaymentNotFound;
import com.homa.payment.usecase.port.out.Ledger;
import com.homa.payment.usecase.port.out.PaymentRepository;
import com.homa.payment.usecase.port.out.RefundSender;
import java.time.Clock;

/**
 * Sends the money Homa holds for a checkout back to the customer at once, all of it or the part that is the customer's
 * (RES-12, CHANGE-7). A payment that is not held, such as one that was already refunded when the event came again, is
 * left alone.
 */
final class HeldPaymentRefund {

    private final PaymentRepository payments;
    private final RefundSender refunds;
    private final Ledger ledger;
    private final Clock clock;

    HeldPaymentRefund(PaymentRepository payments, RefundSender refunds, Ledger ledger, Clock clock) {
        this.payments = payments;
        this.refunds = refunds;
        this.ledger = ledger;
        this.clock = clock;
    }

    Payment ofCheckout(String checkoutId) {
        return payments.find(new CheckoutId(checkoutId))
                .orElseThrow(() -> new PaymentNotFound("There is no checkout " + checkoutId));
    }

    void refundInFull(Payment payment) {
        if (payment.held()) {
            send(payment, payment.refundInFull());
        }
    }

    /** Sends {@code part} of the held money back now. The rest of it stays held for the provider's payout (PAID-4). */
    void refund(Payment payment, Money part) {
        if (payment.held()) {
            send(payment, payment.refund(part));
        }
    }

    private void send(Payment payment, Refund refund) {
        payments.save(payment);
        refunds.refund(refund.payment().value(), refund.amount());
        ledger.append(LedgerEntry.of(
                LedgerEntry.Kind.REFUND_SENT,
                new ReservationId(payment.checkoutId().value()),
                refund.amount(),
                clock.instant()));
    }
}
