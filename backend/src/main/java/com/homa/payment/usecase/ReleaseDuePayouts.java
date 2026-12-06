package com.homa.payment.usecase;

import com.homa.payment.domain.LedgerEntry;
import com.homa.payment.domain.Payout;
import com.homa.payment.usecase.dto.PayoutReleaseRequest;
import com.homa.payment.usecase.dto.PayoutReleaseResponse;
import com.homa.payment.usecase.exception.TransferRejected;
import com.homa.payment.usecase.port.in.DuePayoutReleaser;
import com.homa.payment.usecase.port.out.LedgerRepository;
import com.homa.payment.usecase.port.out.OpenReportCounts;
import com.homa.payment.usecase.port.out.PaymentNotifier;
import com.homa.payment.usecase.port.out.PayoutAccounts;
import com.homa.payment.usecase.port.out.PayoutRepository;
import com.homa.payment.usecase.port.out.PayoutTransferer;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

public final class ReleaseDuePayouts implements DuePayoutReleaser {

    private final PayoutRepository payouts;
    private final OpenReportCounts openReports;
    private final PayoutAccounts accounts;
    private final PayoutTransferer transferer;
    private final LedgerRepository ledger;
    private final PaymentNotifier notifier;
    private final Clock clock;

    public ReleaseDuePayouts(
            PayoutRepository payouts,
            OpenReportCounts openReports,
            PayoutAccounts accounts,
            PayoutTransferer transferer,
            LedgerRepository ledger,
            PaymentNotifier notifier,
            Clock clock) {
        this.payouts = payouts;
        this.openReports = openReports;
        this.accounts = accounts;
        this.transferer = transferer;
        this.ledger = ledger;
        this.notifier = notifier;
        this.clock = clock;
    }

    @Override
    public PayoutReleaseResponse releaseDue(PayoutReleaseRequest request) {
        Instant now = clock.instant();
        int paid = 0;
        int retryPending = 0;
        for (Payout payout : payouts.waiting()) {
            if (!payout.isDue(now, openReports.of(payout.reservationId()), accounts.isVerified(payout.providerId()))) {
                continue;
            }
            try {
                transferer.transfer(payout.providerId(), payout.net(), payout.id());
                Payout done = payout.paid(now);
                payouts.save(done);
                ledger.append(new LedgerEntry(UUID.randomUUID().toString(), now, LedgerEntry.Kind.PAYOUT_PAID, done.reservationId(), done.providerId(), done.net()));
                notifier.providerToldPayoutSent(done.providerId(), done);
                paid++;
            } catch (TransferRejected rejected) {
                payouts.save(payout.transferFailed());
                retryPending++;
            }
        }
        return new PayoutReleaseResponse(paid, retryPending);
    }
}
