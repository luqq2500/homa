package com.homa.reservation.usecase;

import com.homa.reservation.domain.Checkout;
import com.homa.reservation.domain.ReservationId;
import com.homa.reservation.usecase.port.out.CheckoutRepository;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** Checkouts kept in memory. */
final class InMemoryCheckouts implements CheckoutRepository {

    private final Map<ReservationId, Checkout> stored = new LinkedHashMap<>();

    @Override
    public Optional<Checkout> find(ReservationId id) {
        return Optional.ofNullable(stored.get(id));
    }

    @Override
    public void save(Checkout checkout) {
        stored.put(checkout.id(), checkout);
    }

    int count() {
        return stored.size();
    }

    Checkout only() {
        return stored.values().iterator().next();
    }
}
