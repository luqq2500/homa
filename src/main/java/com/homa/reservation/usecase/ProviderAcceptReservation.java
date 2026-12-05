package com.homa.reservation.usecase;

import com.homa.reservation.domain.Reservation;
import com.homa.reservation.usecase.dto.AcceptReservationRequest;
import com.homa.reservation.usecase.dto.AcceptReservationResponse;
import com.homa.reservation.usecase.port.in.ReservationAcceptor;
import com.homa.reservation.usecase.port.out.CustomerProfileRepository;
import com.homa.reservation.usecase.port.out.ProviderTermsRepository;
import com.homa.reservation.usecase.port.out.ReservationNotifier;
import com.homa.reservation.usecase.port.out.ReservationRepository;
import java.time.Clock;

/** A provider that takes requests accepts one by its deadline, and the reservation is Reserved (RES-15, RES-16). */
public final class ProviderAcceptReservation implements ReservationAcceptor {

    private final ReservationLookup lookup;
    private final ReservationRepository reservations;
    private final ReservationNotices notices;
    private final Clock clock;

    public ProviderAcceptReservation(
            ReservationRepository reservations,
            CustomerProfileRepository customers,
            ProviderTermsRepository providers,
            ReservationNotifier notifier,
            Clock clock) {
        this.lookup = new ReservationLookup(reservations, customers, providers);
        this.reservations = reservations;
        this.notices = new ReservationNotices(customers, providers, notifier);
        this.clock = clock;
    }

    @Override
    public AcceptReservationResponse accept(AcceptReservationRequest request) {
        Reservation reservation = lookup.ofProvider(request.account(), request.reservationId());
        reservation.accept(clock.instant());
        reservations.save(reservation);
        notices.reserved(reservation);
        return new AcceptReservationResponse(reservation.status().label());
    }
}
