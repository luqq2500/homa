package com.homa.payment.usecase;

import com.homa.kernel.Money;
import com.homa.payment.usecase.port.out.PaymentGateway;
import com.homa.payment.usecase.port.out.PaymentSession;
import java.util.ArrayList;
import java.util.List;

/** A payment provider that opens a payment page for every checkout, and remembers what it was asked. */
final class StubPaymentGateway implements PaymentGateway {

    record Started(String checkoutId, Money amount) {}

    private final List<Started> started = new ArrayList<>();

    @Override
    public PaymentSession startPayment(String checkoutId, Money amount) {
        started.add(new Started(checkoutId, amount));
        return new PaymentSession("https://pay.example/" + checkoutId + "/" + started.size());
    }

    List<Started> started() {
        return started;
    }
}
