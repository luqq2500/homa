package com.homa.payment.usecase.ie;

import com.homa.payment.domain.CheckoutId;
import com.homa.payment.domain.Payment;
import com.homa.payment.domain.Refund;
import com.homa.payment.usecase.exception.PaymentNotFound;
import com.homa.payment.usecase.port.out.PaymentRepository;
import com.homa.payment.usecase.port.out.RefundSender;

/**
 * Sends the money Homa holds for a checkout back to the customer, in full and at once (RES-12, CHANGE-7). A payment
 * that is not held, such as one that was already refunded when the event came again, is left alone.
 */
final class HeldPaymentRefund {

    private final PaymentRepository payments;
    private final RefundSender refunds;

    HeldPaymentRefund(PaymentRepository payments, RefundSender refunds) {
        this.payments = payments;
        this.refunds = refunds;
    }

    Payment ofCheckout(String checkoutId) {
        return payments.find(new CheckoutId(checkoutId))
                .orElseThrow(() -> new PaymentNotFound("There is no checkout " + checkoutId));
    }

    void refundInFull(Payment payment) {
        if (!payment.held()) {
            return;
        }
        Refund refund = payment.refundInFull();
        payments.save(payment);
        refunds.refund(refund.payment().value(), refund.amount());
    }
}
