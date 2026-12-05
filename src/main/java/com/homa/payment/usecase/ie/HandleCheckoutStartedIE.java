package com.homa.payment.usecase.ie;

import com.homa.ie.events.CheckoutStartedIE;
import com.homa.payment.domain.CheckoutId;
import com.homa.payment.domain.Payment;
import com.homa.payment.usecase.port.in.CheckoutStartedIEHandler;
import com.homa.payment.usecase.port.out.PaymentRepository;

/** A checkout started: Payment waits for its customer to pay the amount it was priced at (RES-7). */
public final class HandleCheckoutStartedIE implements CheckoutStartedIEHandler {

    private final PaymentRepository payments;

    public HandleCheckoutStartedIE(PaymentRepository payments) {
        this.payments = payments;
    }

    @Override
    public void handle(CheckoutStartedIE event) {
        CheckoutId checkoutId = new CheckoutId(event.checkoutId());
        if (payments.find(checkoutId).isPresent()) {
            return;
        }
        payments.save(Payment.expect(checkoutId, event.customerAccount(), event.amount()));
    }
}
