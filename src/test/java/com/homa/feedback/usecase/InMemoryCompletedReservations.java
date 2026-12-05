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
        return Optional.ofNullable(stored.get(id));
    }

    @Override
    public void save(CompletedReservation reservation) {
        stored.put(reservation.id(), reservation);
    }

    @Override
    public List<CompletedReservation> findOfCustomer(CustomerId customer) {
        return stored.values().stream().filter(reservation -> reservation.customerId().equals(customer)).toList();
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
}
