package com.homa.reservation.usecase.ie;

import com.homa.ie.events.ProviderSuspendedIE;
import com.homa.reservation.domain.ProviderId;
import com.homa.reservation.domain.Reservation;
import com.homa.reservation.usecase.ReservationEnding;
import com.homa.reservation.usecase.port.in.ProviderSuspendedIEHandler;
import com.homa.reservation.usecase.port.out.CustomerScheduleRepository;
import com.homa.reservation.usecase.port.out.ProviderScheduleRepository;
import com.homa.reservation.usecase.port.out.ReservationIEPublisher;
import com.homa.reservation.usecase.port.out.ReservationRepository;
import java.time.Clock;

/**
 * Support suspended a provider: every Requested and Reserved reservation of it ends, a job in progress stops, and each
 * customer is refunded in full (REPORT-11). A Completed job is left alone.
 */
public final class HandleProviderSuspendedIE implements ProviderSuspendedIEHandler {

    private final ReservationRepository reservations;
    private final ReservationEnding ending;
    private final Clock clock;

    public HandleProviderSuspendedIE(
            ReservationRepository reservations,
            ProviderScheduleRepository providerSchedules,
            CustomerScheduleRepository customerSchedules,
            ReservationIEPublisher publisher,
            Clock clock) {
        this.reservations = reservations;
        this.ending = new ReservationEnding(reservations, providerSchedules, customerSchedules, publisher, clock);
        this.clock = clock;
    }

    @Override
    public void handle(ProviderSuspendedIE event) {
        for (Reservation reservation : reservations.findOpenOfProvider(new ProviderId(event.providerId()))) {
            ending.settle(reservation, reservation.stopForSuspension(clock.instant()));
        }
    }
}
