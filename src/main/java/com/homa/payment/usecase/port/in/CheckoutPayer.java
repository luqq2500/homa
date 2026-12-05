package com.homa.payment.usecase.port.in;

import com.homa.payment.usecase.dto.PayCheckoutRequest;
import com.homa.payment.usecase.dto.PayCheckoutResponse;

/** A customer pays for a checkout. */
public interface CheckoutPayer {

    PayCheckoutResponse pay(PayCheckoutRequest request);
}
