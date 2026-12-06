package com.homa.reservation.usecase;

import com.homa.reservation.domain.Reservation;
import com.homa.reservation.usecase.exception.NotYourReservation;
import com.homa.reservation.usecase.exception.ReservationNotFound;
import com.homa.reservation.usecase.port.out.ReservationRepository;

/** What most use cases begin with: the reservation they act on, and whose it is. */
final class Reservations {

    private Reservations() {}

    static Reservation load(ReservationRepository reservations, String reservationId) {
        return reservations.find(reservationId).orElseThrow(() -> new ReservationNotFound("There is no reservation " + reservationId));
    }

    static Reservation ofCustomer(ReservationRepository reservations, String reservationId, String customerId) {
        Reservation reservation = load(reservations, reservationId);
        if (!reservation.checkout().customer().customerId().equals(customerId)) {
            throw new NotYourReservation("Reservation " + reservationId + " is not this customer's");
        }
        return reservation;
    }

    static Reservation ofProvider(ReservationRepository reservations, String reservationId, String providerId) {
        Reservation reservation = load(reservations, reservationId);
        if (!reservation.checkout().terms().providerId().equals(providerId)) {
            throw new NotYourReservation("Reservation " + reservationId + " is not this provider's");
        }
        return reservation;
    }
}
