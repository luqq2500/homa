package com.homa.reservation.usecase;

import com.homa.reservation.domain.Reservation;
import com.homa.reservation.usecase.dto.ReservationAcceptanceRequest;
import com.homa.reservation.usecase.dto.ReservationAcceptanceResponse;
import com.homa.reservation.usecase.port.in.ReservationAcceptor;
import com.homa.reservation.usecase.port.out.ReservationNotifier;
import com.homa.reservation.usecase.port.out.ReservationRepository;
import java.time.Clock;

public final class AcceptReservation implements ReservationAcceptor {

    private final ReservationRepository reservations;
    private final ReservationNotifier notifier;
    private final Clock clock;

    public AcceptReservation(ReservationRepository reservations, ReservationNotifier notifier, Clock clock) {
        this.reservations = reservations;
        this.notifier = notifier;
        this.clock = clock;
    }

    @Override
    public ReservationAcceptanceResponse accept(ReservationAcceptanceRequest request) {
        Reservation accepted = Reservations.ofProvider(reservations, request.reservationId(), request.providerId()).accept(clock.instant());
        reservations.save(accepted);
        notifier.customerToldReserved(accepted);
        return new ReservationAcceptanceResponse(accepted.status().name());
    }
}
