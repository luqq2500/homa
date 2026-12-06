package com.homa.reservation.usecase.ie;

import com.homa.ie.events.ReportResolvedIE;
import com.homa.reservation.domain.Reservation;
import com.homa.reservation.usecase.ReservationEnder;
import com.homa.reservation.usecase.port.in.ReportResolvedIEHandler;
import com.homa.reservation.usecase.port.out.ReservationNotifier;
import com.homa.reservation.usecase.port.out.ReservationRepository;
import java.time.Clock;

/** Applies what Support decided: a confirmed no-show refunds in full or charges the fee; any other report has no money outcome (RPT-11). */
public final class HandleReportResolvedIE implements ReportResolvedIEHandler {

    private final ReservationRepository reservations;
    private final ReservationEnder ender;
    private final ReservationNotifier notifier;
    private final Clock clock;

    public HandleReportResolvedIE(ReservationRepository reservations, ReservationEnder ender, ReservationNotifier notifier, Clock clock) {
        this.reservations = reservations;
        this.ender = ender;
        this.notifier = notifier;
        this.clock = clock;
    }

    @Override
    public void handle(ReportResolvedIE event) {
        reservations.find(event.reservationId()).ifPresent(found -> {
            Reservation reservation = found.reportResolved();
            switch (event.outcome()) {
                case "PROVIDER_NO_SHOW_CONFIRMED" -> applied(reservation.providerNoShowConfirmed(clock.instant()));
                case "CUSTOMER_NO_SHOW_CONFIRMED" -> applied(reservation.customerNoShowConfirmed(clock.instant()));
                default -> reservations.save(reservation);
            }
        });
    }

    private void applied(Reservation ended) {
        ender.ended(ended);
        notifier.bothToldReportOutcome(ended);
    }
}
