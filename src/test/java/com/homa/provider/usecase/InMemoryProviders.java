package com.homa.provider.usecase;

import com.homa.provider.domain.Provider;
import com.homa.provider.domain.ProviderId;
import com.homa.provider.domain.SignInSubject;
import com.homa.provider.usecase.port.out.ProviderRepository;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Keeps a copy of what is saved and hands out a fresh copy, as a database does, so an unsaved change is lost. */
final class InMemoryProviders implements ProviderRepository {

    private final Map<ProviderId, Provider> stored = new LinkedHashMap<>();

    @Override
    public Optional<Provider> findById(ProviderId id) {
        return Optional.ofNullable(stored.get(id)).map(InMemoryProviders::copy);
    }

    @Override
    public Optional<Provider> findBySignInSubject(SignInSubject subject) {
        return stored.values().stream()
                .filter(provider -> provider.signInSubject().equals(subject))
                .findFirst()
                .map(InMemoryProviders::copy);
    }

    /** The real store gives no order, so this one gives the least convenient: the highest ID first. */
    @Override
    public List<Provider> findAllById(Collection<ProviderId> ids) {
        return ids.stream()
                .filter(stored::containsKey)
                .map(id -> copy(stored.get(id)))
                .sorted(Comparator.comparing((Provider provider) -> provider.id().value()).reversed())
                .toList();
    }

    @Override
    public boolean isOnAnOpenTeam(com.homa.provider.domain.PersonId person) {
        return stored.values().stream().anyMatch(provider -> !provider.closed() && provider.includes(person));
    }

    @Override
    public void save(Provider provider) {
        stored.put(provider.id(), copy(provider));
    }

    int count() {
        return stored.size();
    }

    private static Provider copy(Provider p) {
        return Provider.restore(
                p.id(),
                p.name(),
                p.personId(),
                p.signInSubject(),
                p.helpers(),
                p.payoutAccount().orElse(null),
                p.closed(),
                p.suspended());
    }
}
