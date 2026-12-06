package com.homa.reservation.usecase;

import com.homa.reservation.domain.Reservation;
import com.homa.reservation.usecase.dto.CustomerCancellationRequest;
import com.homa.reservation.usecase.dto.CustomerCancellationResponse;
import com.homa.reservation.usecase.port.in.CustomerCanceller;
import com.homa.reservation.usecase.port.out.ReservationNotifier;
import com.homa.reservation.usecase.port.out.ReservationRepository;
import java.time.Clock;

public final class CancelReservationAsCustomer implements CustomerCanceller {

    private final ReservationRepository reservations;
    private final ReservationEnder ender;
    private final ReservationNotifier notifier;
    private final Clock clock;

    public CancelReservationAsCustomer(ReservationRepository reservations, ReservationEnder ender, ReservationNotifier notifier, Clock clock) {
        this.reservations = reservations;
        this.ender = ender;
        this.notifier = notifier;
        this.clock = clock;
    }

    @Override
    public CustomerCancellationResponse cancel(CustomerCancellationRequest request) {
        Reservation cancelled = Reservations.ofCustomer(reservations, request.reservationId(), request.customerId()).cancelByCustomer(clock.instant());
        ender.ended(cancelled);
        notifier.providerToldCustomerEnded(cancelled);
        return new CustomerCancellationResponse(cancelled.outcome().refundToCustomer(), cancelled.outcome().earnedByProvider());
    }
}
