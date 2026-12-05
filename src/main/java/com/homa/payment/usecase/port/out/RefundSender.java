package com.homa.payment.usecase.port.out;

import com.homa.kernel.Money;

/** The payment provider, sending money back. */
public interface RefundSender {

    /**
     * Sends {@code amount} of the payment back to the customer. Sending the same refund again is harmless, so a refund
     * that is tried again after a failure is sent once.
     */
    void refund(String paymentReference, Money amount);
}
