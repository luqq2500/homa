package com.homa.payment.usecase;

import com.homa.payment.domain.Payout;
import com.homa.payment.usecase.dto.EarningsRequest;
import com.homa.payment.usecase.dto.EarningsResponse;
import com.homa.payment.usecase.port.in.EarningsViewer;
import com.homa.payment.usecase.port.out.LedgerRepository;
import com.homa.payment.usecase.port.out.OpenReportCounts;
import com.homa.payment.usecase.port.out.PayoutAccounts;
import com.homa.payment.usecase.port.out.PayoutRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;

public final class ViewEarnings implements EarningsViewer {

    private final PayoutRepository payouts;
    private final OpenReportCounts openReports;
    private final PayoutAccounts accounts;
    private final LedgerRepository ledger;
    private final Clock clock;

    public ViewEarnings(PayoutRepository payouts, OpenReportCounts openReports, PayoutAccounts accounts, LedgerRepository ledger, Clock clock) {
        this.payouts = payouts;
        this.openReports = openReports;
        this.accounts = accounts;
        this.ledger = ledger;
        this.clock = clock;
    }

    @Override
    public EarningsResponse view(EarningsRequest request) {
        Instant now = clock.instant();
        List<EarningsResponse.Payout> shown = payouts.ofProvider(request.providerId()).stream()
                .filter(p -> p.status() != Payout.Status.VOIDED)
                .sorted(Comparator.comparing(Payout::releasableAt).reversed())
                .map(p -> {
                    var waitingFor = p.waitingFor(now, openReports.of(p.reservationId()), accounts.isVerified(p.providerId()));
                    return new EarningsResponse.Payout(
                            p.reservationId(),
                            p.kind().name(),
                            p.gross(),
                            p.fee(),
                            p.net(),
                            p.status().name(),
                            waitingFor.map(Enum::name).orElse(null),
                            waitingFor.filter(r -> r == Payout.WaitReason.PROTECTION_WINDOW).map(r -> p.releasableAt()).orElse(null),
                            p.paidAt());
                })
                .toList();
        return new EarningsResponse(shown, ledger.ofProvider(request.providerId()).paidTo(request.providerId(), YearMonth.of(request.year(), request.month())));
    }
}
