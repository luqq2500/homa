package com.homa.support.usecase;

import com.homa.support.domain.ProviderId;
import com.homa.support.domain.ReservationFacts;
import com.homa.support.domain.ReservationId;
import com.homa.support.usecase.port.out.ReservationFactsRepository;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

final class InMemoryReservationFacts implements ReservationFactsRepository {

    private final Map<ReservationId, ReservationFacts> stored = new LinkedHashMap<>();

    @Override
    public Optional<ReservationFacts> find(ReservationId id) {
        return Optional.ofNullable(stored.get(id));
    }

    @Override
    public java.util.List<ReservationFacts> findOfCustomer(com.homa.support.domain.CustomerId customer) {
        return stored.values().stream().filter(facts -> facts.customerId().equals(customer)).toList();
    }

    @Override
    public void save(ReservationFacts facts) {
        stored.put(facts.reservationId(), facts);
    }

    void forget(ReservationId id) {
        stored.remove(id);
    }

    @Override
    public boolean knowsProvider(ProviderId provider) {
        return stored.values().stream().anyMatch(facts -> facts.providerId().equals(provider));
    }
}
