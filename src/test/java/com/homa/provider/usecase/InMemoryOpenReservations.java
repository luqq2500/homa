package com.homa.provider.usecase;

import com.homa.provider.domain.ProviderId;
import com.homa.provider.usecase.port.out.OpenReservationRepository;
import java.util.HashMap;
import java.util.Map;

/** What each provider has open, kept in memory. A reservation that was told ended stays ended whatever is told after. */
final class InMemoryOpenReservations implements OpenReservationRepository {

    private record Entry(ProviderId provider, boolean open) {}

    private final Map<String, Entry> entries = new HashMap<>();

    @Override
    public void opened(String reservationId, ProviderId provider) {
        entries.putIfAbsent(reservationId, new Entry(provider, true));
    }

    @Override
    public void closedOut(String reservationId, ProviderId provider) {
        entries.put(reservationId, new Entry(provider, false));
    }

    @Override
    public int countFor(ProviderId provider) {
        return (int) entries.values().stream()
                .filter(entry -> entry.provider().equals(provider) && entry.open())
                .count();
    }
}
