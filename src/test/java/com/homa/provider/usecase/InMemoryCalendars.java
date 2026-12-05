package com.homa.provider.usecase;

import com.homa.provider.domain.CalendarSync;
import com.homa.provider.domain.ProviderId;
import com.homa.provider.usecase.port.out.CalendarSyncRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

final class InMemoryCalendars implements CalendarSyncRepository {

    private final Map<ProviderId, CalendarSync> stored = new LinkedHashMap<>();

    @Override
    public Optional<CalendarSync> findByProviderId(ProviderId providerId) {
        return Optional.ofNullable(stored.get(providerId)).map(InMemoryCalendars::copy);
    }

    @Override
    public List<CalendarSync> findAllConnected() {
        return stored.values().stream()
                .filter(sync -> !sync.connections().isEmpty())
                .map(InMemoryCalendars::copy)
                .toList();
    }

    @Override
    public void save(CalendarSync sync) {
        stored.put(sync.providerId(), copy(sync));
    }

    private static CalendarSync copy(CalendarSync s) {
        return CalendarSync.restore(s.providerId(), s.connections(), s.busy(), s.lastSyncedAt().orElse(null), s.failing());
    }
}
