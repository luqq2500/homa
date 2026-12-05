package com.homa.reservation.usecase.ie;

import com.homa.ie.events.NoShowConfirmedIE;
import com.homa.reservation.domain.MoneyOutcome;
import com.homa.reservation.domain.Reservation;
import com.homa.reservation.domain.ReservationId;
import com.homa.reservation.usecase.ReservationEnding;
import com.homa.reservation.usecase.exception.ReservationNotFound;
import com.homa.reservation.usecase.port.in.NoShowConfirmedIEHandler;
import com.homa.reservation.usecase.port.out.CustomerScheduleRepository;
import com.homa.reservation.usecase.port.out.ProviderScheduleRepository;
import com.homa.reservation.usecase.port.out.ReservationIEPublisher;
import com.homa.reservation.usecase.port.out.ReservationRepository;
import java.time.Clock;

/**
 * Support confirmed a no-show. A Provider No Show refunds the customer in full, even when the provider already marked the
 * job Completed, and a Customer No Show has the customer pay the Base Cancellation Fee and the travel fee. The
 * reservation decides, and Payment is told what each side gets (REPORT-6, REPORT-7, REPORT-8).
 */
public final class HandleNoShowConfirmedIE implements NoShowConfirmedIEHandler {

    private final ReservationRepository reservations;
    private final ReservationEnding ending;
    private final Clock clock;

    public HandleNoShowConfirmedIE(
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
    public void handle(NoShowConfirmedIE event) {
        Reservation reservation = reservations.find(new ReservationId(event.reservationId()))
                .orElseThrow(() -> new ReservationNotFound("There is no reservation " + event.reservationId()));
        MoneyOutcome outcome =
                switch (event.noShow()) {
                    case "PROVIDER" -> reservation.confirmProviderNoShow(clock.instant());
                    case "CUSTOMER" -> reservation.confirmCustomerNoShow(clock.instant());
                    default -> throw new IllegalArgumentException("Nobody is known as " + event.noShow());
                };
        ending.settle(reservation, outcome);
    }
}
