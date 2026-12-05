package com.homa.payment.usecase.port.out;

import com.homa.kernel.Money;

/** The payment provider, where a customer pays. */
public interface PaymentGateway {

    /** Opens a payment of {@code amount} for a checkout. Opening another for the same checkout is allowed. */
    PaymentSession startPayment(String checkoutId, Money amount);
}
