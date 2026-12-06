package com.homa.payment.usecase.port.in;

import com.homa.payment.usecase.dto.PaymentConfirmationRequest;
import com.homa.payment.usecase.dto.PaymentConfirmationResponse;

/** The payment provider confirmed a payment: Homa holds it (RES-7). When one checkout is paid twice, the first counts and the other is refunded in full (RES-11). */
public interface PaymentConfirmer {

    PaymentConfirmationResponse confirm(PaymentConfirmationRequest request);
}
