package com.homa.payment.usecase;

import com.homa.kernel.Money;
import com.homa.payment.usecase.exception.TransferFailed;
import com.homa.payment.usecase.port.out.PayoutTransferer;
import java.util.ArrayList;
import java.util.List;

/** A payment provider that sends every transfer it is asked to, unless the test says the next ones bounce. */
final class ScriptedTransfers implements PayoutTransferer {

    record Transfer(String payoutReference, String accountReference, Money amount) {}

    private final List<Transfer> attempted = new ArrayList<>();
    private final List<Transfer> sent = new ArrayList<>();
    private int bounces;

    /** The next {@code times} transfers bounce. */
    void bounceTheNext(int times) {
        bounces = times;
    }

    @Override
    public void transfer(String payoutReference, String accountReference, Money amount) {
        Transfer transfer = new Transfer(payoutReference, accountReference, amount);
        attempted.add(transfer);
        if (bounces > 0) {
            bounces--;
            throw new TransferFailed("The account refused the transfer");
        }
        sent.add(transfer);
    }

    /** Every transfer that was tried, the ones that bounced too. */
    List<Transfer> attempted() {
        return attempted;
    }

    /** The transfers that went through. */
    List<Transfer> sent() {
        return sent;
    }
}
