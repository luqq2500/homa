package com.homa.payment.usecase;

import com.homa.ie.events.TransferFailedIE;
import com.homa.payment.domain.LedgerEntry;
import com.homa.payment.domain.Payout;
import com.homa.payment.usecase.dto.TransferRetryRequest;
import com.homa.payment.usecase.dto.TransferRetryResponse;
import com.homa.payment.usecase.exception.TransferRejected;
import com.homa.payment.usecase.port.in.TransferRetrier;
import com.homa.payment.usecase.port.out.LedgerRepository;
import com.homa.payment.usecase.port.out.PaymentIEPublisher;
import com.homa.payment.usecase.port.out.PaymentNotifier;
import com.homa.payment.usecase.port.out.PayoutRepository;
import com.homa.payment.usecase.port.out.PayoutTransferer;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

public final class RetryTransfers implements TransferRetrier {

    private final PayoutRepository payouts;
    private final PayoutTransferer transferer;
    private final LedgerRepository ledger;
    private final PaymentNotifier notifier;
    private final PaymentIEPublisher publisher;
    private final Clock clock;

    public RetryTransfers(
            PayoutRepository payouts, PayoutTransferer transferer, LedgerRepository ledger, PaymentNotifier notifier, PaymentIEPublisher publisher, Clock clock) {
        this.payouts = payouts;
        this.transferer = transferer;
        this.ledger = ledger;
        this.notifier = notifier;
        this.publisher = publisher;
        this.clock = clock;
    }

    @Override
    public TransferRetryResponse retry(TransferRetryRequest request) {
        Instant now = clock.instant();
        int paid = 0;
        int withSupport = 0;
        for (Payout payout : payouts.retryPending()) {
            try {
                transferer.transfer(payout.providerId(), payout.net(), payout.id());
                Payout done = payout.paid(now);
                payouts.save(done);
                ledger.append(new LedgerEntry(UUID.randomUUID().toString(), now, LedgerEntry.Kind.PAYOUT_PAID, done.reservationId(), done.providerId(), done.net()));
                notifier.providerToldPayoutSent(done.providerId(), done);
                paid++;
            } catch (TransferRejected rejected) {
                Payout failed = payout.transferFailed();
                payouts.save(failed);
                publisher.publish(new TransferFailedIE(UUID.randomUUID(), now, failed.id(), failed.reservationId(), failed.providerId(), failed.net()));
                withSupport++;
            }
        }
        return new TransferRetryResponse(paid, withSupport);
    }
}
