package com.homa.payment.usecase.port.out;

import com.homa.kernel.Money;

/** The payment provider, sending a provider its payout. */
public interface PayoutTransferer {

    /**
     * Sends {@code amount} to the payout account {@code accountReference}. {@code payoutReference} names the payout, so
     * sending the same payout again is harmless: a transfer that is tried again after a failure is sent once.
     *
     * @throws com.homa.payment.usecase.exception.TransferFailed when the money could not be sent
     */
    void transfer(String payoutReference, String accountReference, Money amount);
}
