package com.homa.reservation.usecase;

import com.homa.reservation.domain.CustomerProfile;
import com.homa.reservation.domain.ProviderTerms;
import com.homa.reservation.domain.Reservation;
import com.homa.reservation.usecase.port.out.CustomerProfileRepository;
import com.homa.reservation.usecase.port.out.ProviderTermsRepository;
import com.homa.reservation.usecase.port.out.ReservationNotifier;
import java.util.Optional;

/**
 * Who is told what when a reservation is requested or answered: the provider of a new request with its deadline, and
 * the customer when the reservation is Reserved, Declined or Expired (F2 and F11 journeys, RES-14 to RES-17).
 */
public final class ReservationNotices {

    private final CustomerProfileRepository customers;
    private final ProviderTermsRepository providers;
    private final ReservationNotifier notifier;

    public ReservationNotices(
            CustomerProfileRepository customers, ProviderTermsRepository providers, ReservationNotifier notifier) {
        this.customers = customers;
        this.providers = providers;
        this.notifier = notifier;
    }

    /** The provider is told of a Requested reservation and the deadline to answer it. */
    public void aNewRequest(Reservation reservation) {
        providers.find(reservation.checkout().providerId())
                .map(ProviderTerms::providerAccount)
                .ifPresent(account -> reservation.acceptanceDeadline()
                        .ifPresent(deadline -> notifier.newRequest(account, reservation.id().value(), deadline)));
    }

    public void reserved(Reservation reservation) {
        customerOf(reservation).ifPresent(account -> notifier.reserved(account, reservation.id().value()));
    }

    public void declined(Reservation reservation) {
        customerOf(reservation).ifPresent(account -> notifier.declined(account, reservation.id().value()));
    }

    public void expired(Reservation reservation) {
        customerOf(reservation).ifPresent(account -> notifier.expired(account, reservation.id().value()));
    }

    private Optional<String> customerOf(Reservation reservation) {
        return customers.find(reservation.checkout().customerId()).map(CustomerProfile::account);
    }
}
