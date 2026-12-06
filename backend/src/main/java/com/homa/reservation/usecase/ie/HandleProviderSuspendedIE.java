package com.homa.reservation.usecase.ie;

import com.homa.ie.events.ProviderSuspendedIE;
import com.homa.reservation.domain.Reservation;
import com.homa.reservation.usecase.ReservationEnder;
import com.homa.reservation.usecase.port.in.ProviderSuspendedIEHandler;
import com.homa.reservation.usecase.port.out.ReservationNotifier;
import com.homa.reservation.usecase.port.out.ReservationRepository;
import java.time.Clock;
import java.time.Instant;

/** Every reservation of a suspended provider that hasn't ended is cancelled with a full refund; a job in progress stops (RPT-13). */
public final class HandleProviderSuspendedIE implements ProviderSuspendedIEHandler {

    private final ReservationRepository reservations;
    private final ReservationEnder ender;
    private final ReservationNotifier notifier;
    private final Clock clock;

    public HandleProviderSuspendedIE(ReservationRepository reservations, ReservationEnder ender, ReservationNotifier notifier, Clock clock) {
        this.reservations = reservations;
        this.ender = ender;
        this.notifier = notifier;
        this.clock = clock;
    }

    @Override
    public void handle(ProviderSuspendedIE event) {
        Instant now = clock.instant();
        for (Reservation open : reservations.openOfProvider(event.providerId())) {
            if (now.isBefore(open.jobTime().end())) {
                Reservation cancelled = open.cancelBecauseProviderIsSuspended(now);
                ender.ended(cancelled);
                notifier.bothToldSuspension(cancelled);
            }
        }
    }
}
