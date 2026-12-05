package com.homa.reservation.usecase;

import com.homa.reservation.domain.MoneyOutcome;
import com.homa.reservation.domain.Reservation;
import com.homa.reservation.usecase.dto.DeclineReservationRequest;
import com.homa.reservation.usecase.dto.DeclineReservationResponse;
import com.homa.reservation.usecase.port.in.ReservationDecliner;
import com.homa.reservation.usecase.port.out.CustomerProfileRepository;
import com.homa.reservation.usecase.port.out.CustomerScheduleRepository;
import com.homa.reservation.usecase.port.out.ProviderScheduleRepository;
import com.homa.reservation.usecase.port.out.ProviderTermsRepository;
import com.homa.reservation.usecase.port.out.ReservationIEPublisher;
import com.homa.reservation.usecase.port.out.ReservationNotifier;
import com.homa.reservation.usecase.port.out.ReservationRepository;
import java.time.Clock;

/** A provider declines a request: the customer is refunded in full and the provider's time is free again (HANDLE-1). */
public final class ProviderDeclineReservation implements ReservationDecliner {

    private final ReservationLookup lookup;
    private final ReservationEnding ending;
    private final ReservationNotices notices;
    private final Clock clock;

    public ProviderDeclineReservation(
            ReservationRepository reservations,
            CustomerProfileRepository customers,
            ProviderTermsRepository providers,
            ProviderScheduleRepository providerSchedules,
            CustomerScheduleRepository customerSchedules,
            ReservationIEPublisher publisher,
            ReservationNotifier notifier,
            Clock clock) {
        this.lookup = new ReservationLookup(reservations, customers, providers);
        this.ending = new ReservationEnding(reservations, providerSchedules, customerSchedules, publisher, clock);
        this.notices = new ReservationNotices(customers, providers, notifier);
        this.clock = clock;
    }

    @Override
    public DeclineReservationResponse decline(DeclineReservationRequest request) {
        Reservation reservation = lookup.ofProvider(request.account(), request.reservationId());
        MoneyOutcome outcome = reservation.decline(clock.instant());
        ending.settle(reservation, outcome);
        notices.declined(reservation);
        return new DeclineReservationResponse(reservation.status().label(), outcome.customerRefund().sen());
    }
}
