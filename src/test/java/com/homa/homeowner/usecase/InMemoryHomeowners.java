package com.homa.homeowner.usecase;

import com.homa.homeowner.domain.Homeowner;
import com.homa.homeowner.usecase.port.out.HomeownerRepository;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** Homeowners kept in memory, keyed by account. */
final class InMemoryHomeowners implements HomeownerRepository {

    private final Map<String, Homeowner> stored = new LinkedHashMap<>();

    @Override
    public Optional<Homeowner> findByAccount(String account) {
        return Optional.ofNullable(stored.get(account));
    }

    @Override
    public void save(Homeowner homeowner) {
        stored.put(homeowner.account(), homeowner);
    }

    int count() {
        return stored.size();
    }
}
