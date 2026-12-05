package com.homa.reservation.usecase;

import com.homa.reservation.domain.MoneyOutcome;
import com.homa.reservation.domain.Reservation;
import com.homa.reservation.usecase.dto.WithdrawReservationRequest;
import com.homa.reservation.usecase.dto.WithdrawReservationResponse;
import com.homa.reservation.usecase.port.in.ReservationWithdrawer;
import com.homa.reservation.usecase.port.out.CustomerProfileRepository;
import com.homa.reservation.usecase.port.out.CustomerScheduleRepository;
import com.homa.reservation.usecase.port.out.ProviderScheduleRepository;
import com.homa.reservation.usecase.port.out.ProviderTermsRepository;
import com.homa.reservation.usecase.port.out.ReservationIEPublisher;
import com.homa.reservation.usecase.port.out.ReservationRepository;
import java.time.Clock;

/** A customer withdraws a request that is still waiting, for free and refunded in full (CHANGE-2, CHANGE-3). */
public final class CustomerWithdrawReservation implements ReservationWithdrawer {

    private final ReservationLookup lookup;
    private final ReservationEnding ending;
    private final Clock clock;

    public CustomerWithdrawReservation(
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
    public WithdrawReservationResponse withdraw(WithdrawReservationRequest request) {
        Reservation reservation = lookup.ofCustomer(request.account(), request.reservationId());
        MoneyOutcome outcome = reservation.withdraw(clock.instant());
        ending.settle(reservation, outcome);
        return new WithdrawReservationResponse(reservation.status().label(), outcome.customerRefund().sen());
    }
}
