package com.homa.payment.usecase.port.in;

import com.homa.payment.usecase.dto.RecordPaymentConfirmationRequest;

/** Records that the payment provider confirmed a payment. */
public interface PaymentConfirmationRecorder {

    void record(RecordPaymentConfirmationRequest request);
}
