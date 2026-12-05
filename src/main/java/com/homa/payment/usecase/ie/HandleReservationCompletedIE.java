package com.homa.payment.usecase.ie;

import com.homa.ie.events.ReservationCompletedIE;
import com.homa.payment.domain.Payout;
import com.homa.payment.domain.ProviderId;
import com.homa.payment.domain.ReservationId;
import com.homa.payment.usecase.port.in.ReservationCompletedIEHandler;
import com.homa.payment.usecase.port.out.OpenReports;
import com.homa.payment.usecase.port.out.PayoutRepository;

/**
 * A job was marked Completed: its provider is owed what the job earned, and the payout waits for the Protection Window to
 * end with no open report (PAID-2). A report filed during the job already holds it. A job that was not marked Completed
 * has no payout, so the payout waits for the job (HANDLE-4).
 */
public final class HandleReservationCompletedIE implements ReservationCompletedIEHandler {

    private final PayoutRepository payouts;
    private final OpenReports openReports;

    public HandleReservationCompletedIE(PayoutRepository payouts, OpenReports openReports) {
        this.payouts = payouts;
        this.openReports = openReports;
    }

    @Override
    public void handle(ReservationCompletedIE event) {
        ReservationId reservation = new ReservationId(event.reservationId());
        if (payouts.find(reservation).isPresent()) {
            return;
        }
        payouts.save(Payout.waitingFor(
                reservation,
                new ProviderId(event.providerId()),
                event.providerEarning(),
                event.protectionWindowEnd(),
                openReports.countFor(reservation)));
    }
}
