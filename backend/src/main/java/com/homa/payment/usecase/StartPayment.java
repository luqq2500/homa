package com.homa.payment.usecase;

import com.homa.payment.domain.Payment;
import com.homa.payment.usecase.dto.PaymentStartRequest;
import com.homa.payment.usecase.dto.PaymentStartResponse;
import com.homa.payment.usecase.exception.PaymentNotFound;
import com.homa.payment.usecase.port.in.PaymentStarter;
import com.homa.payment.usecase.port.out.PaymentGateway;
import com.homa.payment.usecase.port.out.PaymentRepository;

public final class StartPayment implements PaymentStarter {

    private final PaymentRepository payments;
    private final PaymentGateway gateway;

    public StartPayment(PaymentRepository payments, PaymentGateway gateway) {
        this.payments = payments;
        this.gateway = gateway;
    }

    @Override
    public PaymentStartResponse start(PaymentStartRequest request) {
        Payment payment = payments.find(request.checkoutId()).orElseThrow(() -> new PaymentNotFound("No payment is due for checkout " + request.checkoutId()));
        return new PaymentStartResponse(gateway.startPayment(payment.checkoutId(), payment.total()), payment.total());
    }
}
