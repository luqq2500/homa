package com.homa.reservation.usecase.port.in;

import com.homa.reservation.usecase.dto.CheckoutStartRequest;
import com.homa.reservation.usecase.dto.CheckoutStartResponse;

/** A customer picks jobs, a time and helpers and sees the total before paying (RES-1 to RES-6, RES-8, RES-9, RES-28). */
public interface CheckoutStarter {

    CheckoutStartResponse start(CheckoutStartRequest request);
}
