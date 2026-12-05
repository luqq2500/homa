package com.homa.reservation.usecase;

import com.homa.reservation.domain.CustomerProfile;
import com.homa.reservation.domain.Reservation;
import com.homa.reservation.domain.ReservationId;
import com.homa.reservation.usecase.exception.ReservationNotFound;
import com.homa.reservation.usecase.port.out.CustomerProfileRepository;
import com.homa.reservation.usecase.port.out.ProviderTermsRepository;
import com.homa.reservation.usecase.port.out.ReservationRepository;

/**
 * Finds a reservation for the person who signed in, and only if they are its customer or its provider. A reservation
 * that is someone else's reads as not found.
 */
final class ReservationLookup {

    private final ReservationRepository reservations;
    private final CustomerProfileRepository customers;
    private final ProviderTermsRepository providers;

    ReservationLookup(
            ReservationRepository reservations, CustomerProfileRepository customers, ProviderTermsRepository providers) {
        this.reservations = reservations;
        this.customers = customers;
        this.providers = providers;
    }

    Reservation ofCustomer(String account, String reservationId) {
        Reservation reservation = find(reservationId);
        if (!isCustomerOf(reservation, account)) {
            throw notFound(reservationId);
        }
        return reservation;
    }

    Reservation ofProvider(String account, String reservationId) {
        Reservation reservation = find(reservationId);
        if (!isProviderOf(reservation, account)) {
            throw notFound(reservationId);
        }
        return reservation;
    }

    Reservation ofEitherParty(String account, String reservationId) {
        Reservation reservation = find(reservationId);
        if (!isCustomerOf(reservation, account) && !isProviderOf(reservation, account)) {
            throw notFound(reservationId);
        }
        return reservation;
    }

    private Reservation find(String reservationId) {
        return reservations.find(new ReservationId(reservationId)).orElseThrow(() -> notFound(reservationId));
    }

    private boolean isCustomerOf(Reservation reservation, String account) {
        return customers.findByAccount(account)
                .map(CustomerProfile::id)
                .filter(reservation.checkout().customerId()::equals)
                .isPresent();
    }

    private boolean isProviderOf(Reservation reservation, String account) {
        return providers.find(reservation.checkout().providerId())
                .filter(terms -> terms.providerAccount().equals(account))
                .isPresent();
    }

    private static ReservationNotFound notFound(String reservationId) {
        return new ReservationNotFound("There is no reservation " + reservationId + " for you");
    }
}
