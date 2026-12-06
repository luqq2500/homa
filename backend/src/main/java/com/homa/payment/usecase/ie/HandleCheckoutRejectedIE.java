package com.homa.payment.usecase.ie;

import com.homa.ie.events.CheckoutRejectedIE;
import com.homa.payment.domain.Refund;
import com.homa.payment.usecase.RefundIssuer;
import com.homa.payment.usecase.port.in.CheckoutRejectedIEHandler;
import com.homa.payment.usecase.port.out.PaymentNotifier;
import com.homa.payment.usecase.port.out.PaymentRepository;

/** A payment that no longer fits is refunded in full, straight away (RES-10). */
public final class HandleCheckoutRejectedIE implements CheckoutRejectedIEHandler {

    private final PaymentRepository payments;
    private final RefundIssuer refunds;
    private final PaymentNotifier notifier;

    public HandleCheckoutRejectedIE(PaymentRepository payments, RefundIssuer refunds, PaymentNotifier notifier) {
        this.payments = payments;
        this.refunds = refunds;
        this.notifier = notifier;
    }

    @Override
    public void handle(CheckoutRejectedIE event) {
        payments.find(event.checkoutId()).ifPresent(payment -> payment.heldCharge().ifPresent(charge -> {
            refunds.issue(payment, charge, charge.amount(), Refund.Reason.PAYMENT_DID_NOT_COUNT);
            notifier.customerToldPaymentRefunded(payment.customerId(), payment.checkoutId());
        }));
    }
}
