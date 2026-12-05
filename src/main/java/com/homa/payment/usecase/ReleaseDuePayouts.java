package com.homa.payment.usecase;

import com.homa.payment.domain.Payout;
import com.homa.payment.usecase.port.in.PayoutReleaser;
import com.homa.payment.usecase.port.out.Ledger;
import com.homa.payment.usecase.port.out.PayoutAccountRepository;
import com.homa.payment.usecase.port.out.PayoutRepository;
import com.homa.payment.usecase.port.out.PayoutTransferer;
import java.time.Clock;
import java.time.Instant;

/**
 * Sends each payout whose Protection Window has ended with every report resolved, less Homa's platform fee: a job's
 * payout when the job is Completed, and a fee payout like it (PAID-2, PAID-3, PAID-4).
 */
public final class ReleaseDuePayouts implements PayoutReleaser {

    private final PayoutRepository payouts;
    private final PayoutTransfer transfer;
    private final Clock clock;

    public ReleaseDuePayouts(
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
    public int release() {
        Instant now = clock.instant();
        int sent = 0;
        for (Payout payout : payouts.findWaitingToBeSent(now)) {
            if (transfer.attempt(payout, now)) {
                sent++;
            }
        }
        return sent;
    }
}
