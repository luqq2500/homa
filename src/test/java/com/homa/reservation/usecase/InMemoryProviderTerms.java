package com.homa.reservation.usecase;

import com.homa.reservation.domain.ProviderId;
import com.homa.reservation.domain.ProviderTerms;
import com.homa.reservation.usecase.port.out.ProviderTermsRepository;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Provider terms kept in memory. */
final class InMemoryProviderTerms implements ProviderTermsRepository {

    private final Map<ProviderId, ProviderTerms> stored = new HashMap<>();

    @Override
    public Optional<ProviderTerms> find(ProviderId providerId) {
        return Optional.ofNullable(stored.get(providerId));
    }

    @Override
    public void save(ProviderTerms terms) {
        stored.put(terms.id(), terms);
    }

    void forget(ProviderId providerId) {
        stored.remove(providerId);
    }
}
