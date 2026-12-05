package com.homa.payment.usecase.ie;

import com.homa.ie.events.CheckoutRejectedIE;
import com.homa.payment.usecase.port.in.CheckoutRejectedIEHandler;
import com.homa.payment.usecase.port.out.PaymentRepository;
import com.homa.payment.usecase.port.out.RefundSender;

/** A paid checkout could not become a reservation: the customer gets all of it back at once (RES-12). */
public final class HandleCheckoutRejectedIE implements CheckoutRejectedIEHandler {

    private final HeldPaymentRefund refund;

    public HandleCheckoutRejectedIE(PaymentRepository payments, RefundSender refunds) {
        this.refund = new HeldPaymentRefund(payments, refunds);
    }

    @Override
    public void handle(CheckoutRejectedIE event) {
        refund.refundInFull(refund.ofCheckout(event.checkoutId()));
    }
}
