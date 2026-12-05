package com.homa.feedback.usecase;

import com.homa.feedback.domain.CompletedReservation;
import com.homa.feedback.domain.CustomerId;
import com.homa.feedback.domain.HomaRating;
import com.homa.feedback.domain.ReservationId;
import com.homa.feedback.usecase.port.out.CompletedReservationRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

final class InMemoryCompletedReservations implements CompletedReservationRepository {

    private final Map<ReservationId, CompletedReservation> stored = new LinkedHashMap<>();

    @Override
    public Optional<CompletedReservation> find(ReservationId id) {
        return Optional.ofNullable(stored.get(id)).map(InMemoryCompletedReservations::copy);
    }

    @Override
    public void save(CompletedReservation reservation) {
        stored.put(reservation.id(), copy(reservation));
    }

    @Override
    public List<CompletedReservation> findOfCustomer(CustomerId customer) {
        return stored.values().stream()
                .filter(reservation -> reservation.customerId().equals(customer))
                .map(InMemoryCompletedReservations::copy)
                .toList();
    }

    @Override
    public List<HomaRating> ratings() {
        List<HomaRating> all = new ArrayList<>();
        stored.values().forEach(reservation -> all.addAll(reservation.ratings()));
        all.sort(Comparator.comparing(HomaRating::ratedAt).reversed());
        return all;
    }

    int count() {
        return stored.size();
    }

    /** What is stored and what is loaded are copies, as with a database, so only a save keeps a change. */
    private static CompletedReservation copy(CompletedReservation reservation) {
        return CompletedReservation.restore(
                reservation.id(),
                reservation.customerId(),
                reservation.customerAccount().orElse(null),
                reservation.providerAccount(),
                reservation.completedAt(),
                reservation.ratings().stream()
                        .map(rating -> HomaRating.restore(
                                rating.reservationId(),
                                rating.party(),
                                rating.stars(),
                                rating.comment().orElse(null),
                                rating.ratedAt()))
                        .toList());
    }
}
