package com.homa.payment.usecase.ie;

import com.homa.ie.events.ReportResolvedIE;
import com.homa.payment.domain.ReservationId;
import com.homa.payment.usecase.port.in.ReportResolvedIEHandler;
import com.homa.payment.usecase.port.out.OpenReports;
import com.homa.payment.usecase.port.out.PayoutRepository;

/**
 * A report was resolved: its reservation's payout, if it exists, no longer waits for it. The payout is sent once its
 * Protection Window has ended and no other report is open (PAID-2, PAID-4). A report resolved twice frees the payout once.
 */
public final class HandleReportResolvedIE implements ReportResolvedIEHandler {

    private final OpenReports openReports;
    private final PayoutRepository payouts;

    public HandleReportResolvedIE(OpenReports openReports, PayoutRepository payouts) {
        this.openReports = openReports;
        this.payouts = payouts;
    }

    @Override
    public void handle(ReportResolvedIE event) {
        if (!openReports.resolved(event.reportId())) {
            return;
        }
        payouts.find(new ReservationId(event.reservationId())).ifPresent(payout -> {
            payout.reportResolved();
            payouts.save(payout);
        });
    }
}
