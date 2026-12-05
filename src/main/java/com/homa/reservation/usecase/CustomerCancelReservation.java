package com.homa.reservation.usecase;

import com.homa.reservation.domain.MoneyOutcome;
import com.homa.reservation.domain.Reservation;
import com.homa.reservation.usecase.dto.CancelReservationRequest;
import com.homa.reservation.usecase.dto.CancelReservationResponse;
import com.homa.reservation.usecase.port.in.ReservationCanceller;
import com.homa.reservation.usecase.port.out.CustomerProfileRepository;
import com.homa.reservation.usecase.port.out.CustomerScheduleRepository;
import com.homa.reservation.usecase.port.out.ProviderScheduleRepository;
import com.homa.reservation.usecase.port.out.ProviderTermsRepository;
import com.homa.reservation.usecase.port.out.ReservationIEPublisher;
import com.homa.reservation.usecase.port.out.ReservationRepository;
import java.time.Clock;

/**
 * A customer cancels a Reserved reservation: for free until 24 hours before the job start, for the Base Cancellation Fee
 * after that, and for that plus the travel fee once the job has started. The refund is sent as soon as it is decided
 * (CHANGE-4 to CHANGE-7).
 */
public final class CustomerCancelReservation implements ReservationCanceller {

    private final ReservationLookup lookup;
    private final ReservationEnding ending;
    private final Clock clock;

    public CustomerCancelReservation(
            ReservationRepository reservations,
            CustomerProfileRepository customers,
            ProviderTermsRepository providers,
            ProviderScheduleRepository providerSchedules,
            CustomerScheduleRepository customerSchedules,
            ReservationIEPublisher publisher,
            Clock clock) {
        this.lookup = new ReservationLookup(reservations, customers, providers);
        this.ending = new ReservationEnding(reservations, providerSchedules, customerSchedules, publisher, clock);
        this.clock = clock;
    }

    @Override
    public CancelReservationResponse cancel(CancelReservationRequest request) {
        Reservation reservation = lookup.ofCustomer(request.account(), request.reservationId());
        MoneyOutcome outcome = reservation.cancelByCustomer(clock.instant());
        ending.settle(reservation, outcome);
        return new CancelReservationResponse(
                reservation.status().label(), outcome.providerEarning().sen(), outcome.customerRefund().sen());
    }
}
