package com.homa.reservation.usecase;

import com.homa.reservation.domain.MoneyOutcome;
import com.homa.reservation.domain.Reservation;
import com.homa.reservation.usecase.dto.ProviderCancelReservationRequest;
import com.homa.reservation.usecase.dto.ProviderCancelReservationResponse;
import com.homa.reservation.usecase.port.in.ProviderReservationCanceller;
import com.homa.reservation.usecase.port.out.CustomerProfileRepository;
import com.homa.reservation.usecase.port.out.CustomerScheduleRepository;
import com.homa.reservation.usecase.port.out.ProviderScheduleRepository;
import com.homa.reservation.usecase.port.out.ProviderTermsRepository;
import com.homa.reservation.usecase.port.out.ReservationIEPublisher;
import com.homa.reservation.usecase.port.out.ReservationRepository;
import java.time.Clock;

/** A provider cancels a Reserved reservation: the customer is refunded in full, at once (HANDLE-2, CHANGE-7). */
public final class ProviderCancelReservation implements ProviderReservationCanceller {

    private final ReservationLookup lookup;
    private final ReservationEnding ending;
    private final Clock clock;

    public ProviderCancelReservation(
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
    public ProviderCancelReservationResponse cancel(ProviderCancelReservationRequest request) {
        Reservation reservation = lookup.ofProvider(request.account(), request.reservationId());
        MoneyOutcome outcome = reservation.cancelByProvider(clock.instant());
        ending.settle(reservation, outcome);
        return new ProviderCancelReservationResponse(reservation.status().label(), outcome.customerRefund().sen());
    }
}
