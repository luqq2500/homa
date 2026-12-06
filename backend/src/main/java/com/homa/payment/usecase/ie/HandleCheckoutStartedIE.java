package com.homa.payment.usecase.ie;

import com.homa.ie.events.CheckoutStartedIE;
import com.homa.payment.domain.Payment;
import com.homa.payment.usecase.port.in.CheckoutStartedIEHandler;
import com.homa.payment.usecase.port.out.PaymentRepository;

public final class HandleCheckoutStartedIE implements CheckoutStartedIEHandler {

    private final PaymentRepository payments;

    public HandleCheckoutStartedIE(PaymentRepository payments) {
        this.payments = payments;
    }

    @Override
    public void handle(CheckoutStartedIE event) {
        if (payments.find(event.checkoutId()).isEmpty()) {
            payments.save(Payment.due(event.checkoutId(), event.customerId(), event.providerId(), event.total(), event.platformFeeBasisPoints()));
        }
    }
}
