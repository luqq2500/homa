package com.homa.payment.usecase.ie;

import com.homa.ie.events.ReportOpenedIE;
import com.homa.payment.domain.ReservationId;
import com.homa.payment.usecase.port.in.ReportOpenedIEHandler;
import com.homa.payment.usecase.port.out.OpenReports;
import com.homa.payment.usecase.port.out.PayoutRepository;

/**
 * A report was opened about a reservation: its payout, if it exists already, waits until the report is resolved. A
 * payout made later learns of the report when it is made (PAID-2, PAID-4). A report told twice holds the payout once.
 */
public final class HandleReportOpenedIE implements ReportOpenedIEHandler {

    private final OpenReports openReports;
    private final PayoutRepository payouts;

    public HandleReportOpenedIE(OpenReports openReports, PayoutRepository payouts) {
        this.openReports = openReports;
        this.payouts = payouts;
    }

    @Override
    public void handle(ReportOpenedIE event) {
        ReservationId reservation = new ReservationId(event.reservationId());
        if (!openReports.opened(event.reportId(), reservation)) {
            return;
        }
        payouts.find(reservation).ifPresent(payout -> {
            payout.reportOpened();
            payouts.save(payout);
        });
    }
}
