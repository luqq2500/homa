package com.homa.reservation.usecase;

import com.homa.reservation.domain.CustomerDetailsForProvider;
import com.homa.reservation.domain.Reservation;
import com.homa.reservation.usecase.dto.ProviderReservationRequest;
import com.homa.reservation.usecase.dto.ProviderReservationResponse;
import com.homa.reservation.usecase.port.in.ProviderReservationViewer;
import com.homa.reservation.usecase.port.out.ReservationRepository;

public final class ViewProviderReservation implements ProviderReservationViewer {

    private final ReservationRepository reservations;

    public ViewProviderReservation(ReservationRepository reservations) {
        this.reservations = reservations;
    }

    @Override
    public ProviderReservationResponse view(ProviderReservationRequest request) {
        Reservation r = Reservations.ofProvider(reservations, request.reservationId(), request.providerId());
        CustomerDetailsForProvider customer = r.customerDetailsForProvider();
        return new ProviderReservationResponse(r.id(), r.status().name(), r.checkout().helpers(), r.jobTime().start(), r.jobTime().end(),
                r.checkout().jobs(), r.total(), r.acceptanceDeadline(), customer.name(), customer.city(), customer.address(), customer.arrivalNote());
    }
}
