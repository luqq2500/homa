package com.homa.reservation.usecase;

import com.homa.reservation.domain.Checkout;
import com.homa.reservation.domain.Reservation;
import com.homa.reservation.usecase.dto.ViewReservationRequest;
import com.homa.reservation.usecase.dto.ViewReservationResponse;
import com.homa.reservation.usecase.port.in.ReservationViewer;
import com.homa.reservation.usecase.port.out.CustomerProfileRepository;
import com.homa.reservation.usecase.port.out.MediaStore;
import com.homa.reservation.usecase.port.out.ProviderTermsRepository;
import com.homa.reservation.usecase.port.out.ReservationRepository;

/** The customer or the provider of a reservation sees what was booked and where it stands (RES-8, RES-9). */
public final class ViewReservation implements ReservationViewer {

    private final ReservationLookup lookup;
    private final MediaStore media;

    public ViewReservation(
            ReservationRepository reservations,
            CustomerProfileRepository customers,
            ProviderTermsRepository providers,
            MediaStore media) {
        this.lookup = new ReservationLookup(reservations, customers, providers);
        this.media = media;
    }

    @Override
    public ViewReservationResponse view(ViewReservationRequest request) {
        Reservation reservation = lookup.ofEitherParty(request.account(), request.reservationId());
        Checkout checkout = reservation.checkout();
        return new ViewReservationResponse(
                reservation.id().value(),
                reservation.status().label(),
                checkout.customerId().value(),
                checkout.providerId().value(),
                checkout.jobs(),
                checkout.job().start(),
                checkout.job().end(),
                checkout.terms().helpers(),
                checkout.address().address(),
                checkout.address().city(),
                checkout.address().arrivalNote(),
                reservation.total().sen(),
                reservation.requestedAt(),
                reservation.acceptanceDeadline().orElse(null),
                reservation.afterPhotos().stream().map(media::viewUrl).toList());
    }
}
