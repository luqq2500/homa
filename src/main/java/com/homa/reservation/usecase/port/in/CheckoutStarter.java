package com.homa.reservation.usecase.port.in;

import com.homa.reservation.usecase.dto.StartCheckoutRequest;
import com.homa.reservation.usecase.dto.StartCheckoutResponse;

/** A customer starts a checkout for a provider's time. */
public interface CheckoutStarter {

    StartCheckoutResponse startCheckout(StartCheckoutRequest request);
}
