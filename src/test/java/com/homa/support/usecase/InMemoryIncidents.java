package com.homa.support.usecase;

import com.homa.support.domain.ProviderId;
import com.homa.support.usecase.port.out.ProviderIncidents;
import java.util.ArrayList;
import java.util.List;

/** Incidents kept in memory. A reservation counts once for each kind of incident. */
final class InMemoryIncidents implements ProviderIncidents {

    private record Entry(ProviderId provider, Incident incident) {}

    private final List<Entry> stored = new ArrayList<>();

    @Override
    public void record(ProviderId provider, Incident incident) {
        boolean known = stored.stream()
                .anyMatch(entry -> entry.provider().equals(provider)
                        && entry.incident().kind() == incident.kind()
                        && entry.incident().reservationId().equals(incident.reservationId()));
        if (!known) {
            stored.add(new Entry(provider, incident));
        }
    }

    @Override
    public List<Incident> of(ProviderId provider) {
        return stored.stream()
                .filter(entry -> entry.provider().equals(provider))
                .map(Entry::incident)
                .sorted(java.util.Comparator.comparing(Incident::at))
                .toList();
    }
}
