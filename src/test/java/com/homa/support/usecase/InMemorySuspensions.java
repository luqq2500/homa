package com.homa.support.usecase;

import com.homa.support.domain.ProviderId;
import com.homa.support.domain.Suspension;
import com.homa.support.usecase.port.out.SuspensionRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

final class InMemorySuspensions implements SuspensionRepository {

    private final List<Suspension> stored = new ArrayList<>();

    @Override
    public Optional<Suspension> findActive(ProviderId provider) {
        return stored.stream()
                .filter(suspension -> suspension.providerId().equals(provider) && suspension.active())
                .findFirst()
                .map(InMemorySuspensions::copy);
    }

    @Override
    public void save(Suspension suspension) {
        stored.removeIf(known -> known.providerId().equals(suspension.providerId())
                && known.suspendedAt().equals(suspension.suspendedAt()));
        stored.add(copy(suspension));
    }

    int count() {
        return stored.size();
    }

    private static Suspension copy(Suspension suspension) {
        return Suspension.restore(
                suspension.providerId(),
                suspension.reason(),
                suspension.suspendedAt(),
                suspension.liftedAt().orElse(null));
    }
}
