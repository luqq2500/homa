package com.homa.provider.usecase;

import com.homa.provider.domain.Offering;
import com.homa.provider.domain.ProviderId;
import com.homa.provider.usecase.port.out.OfferingRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

final class InMemoryOfferings implements OfferingRepository {

    private final Map<ProviderId, Offering> stored = new LinkedHashMap<>();

    @Override
    public Optional<Offering> findByProviderId(ProviderId providerId) {
        return Optional.ofNullable(stored.get(providerId)).map(InMemoryOfferings::copy);
    }

    @Override
    public List<Offering> findByCity(String city) {
        return stored.values().stream()
                .filter(offering -> offering.covers(city))
                .map(InMemoryOfferings::copy)
                .toList();
    }

    @Override
    public void save(Offering offering) {
        stored.put(offering.providerId(), copy(offering));
    }

    private static Offering copy(Offering o) {
        return Offering.restore(
                o.providerId(),
                o.jobs(),
                o.tools(),
                o.cities(),
                o.hourlyRate(),
                o.travelFee(),
                o.workingHours().orElse(null),
                o.policy(),
                o.minimumNotice(),
                o.buffer(),
                o.minimumHelpers(),
                o.minimumDuration());
    }
}
