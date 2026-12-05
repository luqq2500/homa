package com.homa.reservation.usecase;

import com.homa.reservation.domain.Checkout;
import com.homa.reservation.domain.CustomerId;
import com.homa.reservation.domain.ProviderId;
import com.homa.reservation.domain.Reservation;
import com.homa.reservation.domain.ReservationId;
import com.homa.reservation.domain.ReservationStatus;
import com.homa.reservation.usecase.port.out.ReservationRepository;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Reservations kept in memory. What is stored and what is loaded are copies, as with a database, so only a save keeps a change. */
final class InMemoryReservations implements ReservationRepository {

    private final Map<ReservationId, Reservation> stored = new LinkedHashMap<>();

    @Override
    public Optional<Reservation> find(ReservationId id) {
        return Optional.ofNullable(stored.get(id)).map(InMemoryReservations::copy);
    }

    @Override
    public void save(Reservation reservation) {
        stored.put(reservation.id(), copy(reservation));
    }

    @Override
    public List<Reservation> findRequestedWithDeadlineReachedBy(Instant now) {
        return stored.values().stream()
                .filter(reservation -> reservation.status() == ReservationStatus.REQUESTED)
                .filter(reservation -> reservation.acceptanceDeadline().orElseThrow().compareTo(now) <= 0)
                .map(InMemoryReservations::copy)
                .toList();
    }

    @Override
    public List<Reservation> findOverdueForCompletion(Instant now) {
        return stored.values().stream()
                .filter(reservation -> reservation.completionReminderDue(now))
                .map(InMemoryReservations::copy)
                .toList();
    }

    @Override
    public List<Reservation> findOpenOfProvider(ProviderId provider) {
        return stored.values().stream()
                .filter(reservation -> reservation.status() == ReservationStatus.REQUESTED
                        || reservation.status() == ReservationStatus.RESERVED)
                .filter(reservation -> reservation.checkout().providerId().equals(provider))
                .map(InMemoryReservations::copy)
                .toList();
    }

    @Override
    public List<Reservation> findOfCustomer(CustomerId customer) {
        return stored.values().stream()
                .filter(reservation -> reservation.checkout().customerId().equals(customer))
                .map(InMemoryReservations::copy)
                .toList();
    }

    @Override
    public List<Reservation> findHoldingAddressWithJobEndedBy(Instant before) {
        return stored.values().stream()
                .filter(reservation -> !reservation.isAnonymised())
                .filter(reservation -> !reservation.checkout().job().end().isAfter(before))
                .map(InMemoryReservations::copy)
                .toList();
    }

    int count() {
        return stored.size();
    }

    private static Reservation copy(Reservation reservation) {
        Checkout checkout = reservation.checkout();
        return Reservation.restore(
                Checkout.restore(
                        checkout.id(),
                        checkout.customerId(),
                        checkout.providerId(),
                        checkout.jobs(),
                        checkout.job(),
                        checkout.address(),
                        checkout.terms(),
                        checkout.total(),
                        checkout.startedAt()),
                reservation.status(),
                reservation.requestedAt(),
                reservation.acceptanceDeadline().orElse(null),
                reservation.endedAt().orElse(null),
                reservation.endCause().orElse(null),
                reservation.afterPhotos(),
                reservation.remindersSent(),
                reservation.version());
    }
}
