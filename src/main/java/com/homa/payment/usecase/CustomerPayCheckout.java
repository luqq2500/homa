package com.homa.payment.usecase;

import com.homa.payment.domain.CheckoutId;
import com.homa.payment.domain.Payment;
import com.homa.payment.usecase.dto.PayCheckoutRequest;
import com.homa.payment.usecase.dto.PayCheckoutResponse;
import com.homa.payment.usecase.exception.PaymentNotFound;
import com.homa.payment.usecase.port.in.CheckoutPayer;
import com.homa.payment.usecase.port.out.PaymentGateway;
import com.homa.payment.usecase.port.out.PaymentRepository;
import com.homa.payment.usecase.port.out.PaymentSession;

/**
 * A customer pays the checkout they started. Paying again while the first payment is still unconfirmed is allowed, such
 * as a card retry; the first one confirmed counts and the others are refunded (RES-13).
 */
public final class CustomerPayCheckout implements CheckoutPayer {

    private final PaymentRepository payments;
    private final PaymentGateway gateway;

    public CustomerPayCheckout(PaymentRepository payments, PaymentGateway gateway) {
        this.payments = payments;
        this.gateway = gateway;
    }

    @Override
    public PayCheckoutResponse pay(PayCheckoutRequest request) {
        Payment payment = payments.find(new CheckoutId(request.checkoutId()))
                .filter(found -> found.customerAccount().equals(request.account()))
                .orElseThrow(() -> new PaymentNotFound("There is no checkout " + request.checkoutId() + " for you to pay"));
        payment.ensureAwaitingPayment();
        PaymentSession session = gateway.startPayment(request.checkoutId(), payment.amount());
        return new PayCheckoutResponse(session.paymentUrl(), payment.amount().sen());
    }
}
