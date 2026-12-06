package com.homa.payment.usecase.port.in;

import com.homa.payment.usecase.dto.PaymentStartRequest;
import com.homa.payment.usecase.dto.PaymentStartResponse;

/** The customer starts paying for a checkout (RES-7). */
public interface PaymentStarter {

    PaymentStartResponse start(PaymentStartRequest request);
}
