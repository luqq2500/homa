package com.homa.payment.usecase;

import com.homa.payment.domain.Payout;
import com.homa.payment.usecase.port.in.TransferRetrier;
import com.homa.payment.usecase.port.out.Ledger;
import com.homa.payment.usecase.port.out.PayoutAccountRepository;
import com.homa.payment.usecase.port.out.PayoutRepository;
import com.homa.payment.usecase.port.out.PayoutTransferer;
import java.time.Clock;
import java.time.Instant;

/** A transfer that failed is tried once more. When that fails too, Support takes over (PAID-6). */
public final class RetryFailedTransfer implements TransferRetrier {

    private final PayoutRepository payouts;
    private final PayoutTransfer transfer;
    private final Clock clock;

    public RetryFailedTransfer(
            PayoutRepository payouts,
            PayoutAccountRepository accounts,
            PayoutTransferer transferer,
            Ledger ledger,
            Clock clock) {
        this.payouts = payouts;
        this.transfer = new PayoutTransfer(payouts, accounts, transferer, ledger);
        this.clock = clock;
    }

    @Override
    public int retry() {
        Instant now = clock.instant();
        int sent = 0;
        for (Payout payout : payouts.findRetrying()) {
            if (transfer.attempt(payout, now)) {
                sent++;
            }
        }
        return sent;
    }
}
