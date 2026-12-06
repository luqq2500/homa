package com.homa.reservation.usecase;

import com.homa.reservation.domain.Reservation;
import com.homa.reservation.usecase.dto.ReservationDeclineRequest;
import com.homa.reservation.usecase.dto.ReservationDeclineResponse;
import com.homa.reservation.usecase.port.in.ReservationDecliner;
import com.homa.reservation.usecase.port.out.ReservationNotifier;
import com.homa.reservation.usecase.port.out.ReservationRepository;
import java.time.Clock;

public final class DeclineReservation implements ReservationDecliner {

    private final ReservationRepository reservations;
    private final ReservationEnder ender;
    private final ReservationNotifier notifier;
    private final Clock clock;

    public DeclineReservation(ReservationRepository reservations, ReservationEnder ender, ReservationNotifier notifier, Clock clock) {
        this.reservations = reservations;
        this.ender = ender;
        this.notifier = notifier;
        this.clock = clock;
    }

    @Override
    public ReservationDeclineResponse decline(ReservationDeclineRequest request) {
        Reservation declined = Reservations.ofProvider(reservations, request.reservationId(), request.providerId()).decline(clock.instant());
        ender.ended(declined);
        notifier.customerToldDeclinedOrExpired(declined);
        return new ReservationDeclineResponse(declined.outcome().refundToCustomer());
    }
}
