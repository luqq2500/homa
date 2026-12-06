package com.homa.reservation.usecase;

import com.homa.reservation.domain.Reservation;
import com.homa.reservation.usecase.dto.ReservationWithdrawalRequest;
import com.homa.reservation.usecase.dto.ReservationWithdrawalResponse;
import com.homa.reservation.usecase.port.in.ReservationWithdrawer;
import com.homa.reservation.usecase.port.out.ReservationNotifier;
import com.homa.reservation.usecase.port.out.ReservationRepository;
import java.time.Clock;

public final class WithdrawReservation implements ReservationWithdrawer {

    private final ReservationRepository reservations;
    private final ReservationEnder ender;
    private final ReservationNotifier notifier;
    private final Clock clock;

    public WithdrawReservation(ReservationRepository reservations, ReservationEnder ender, ReservationNotifier notifier, Clock clock) {
        this.reservations = reservations;
        this.ender = ender;
        this.notifier = notifier;
        this.clock = clock;
    }

    @Override
    public ReservationWithdrawalResponse withdraw(ReservationWithdrawalRequest request) {
        Reservation withdrawn = Reservations.ofCustomer(reservations, request.reservationId(), request.customerId()).withdraw(clock.instant());
        ender.ended(withdrawn);
        notifier.providerToldCustomerEnded(withdrawn);
        return new ReservationWithdrawalResponse(withdrawn.outcome().refundToCustomer());
    }
}
