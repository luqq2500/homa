package com.homa.reservation.usecase;

import com.homa.kernel.Money;
import com.homa.reservation.domain.HomaValues;
import com.homa.reservation.domain.ProviderSearch;
import com.homa.reservation.usecase.dto.ProviderSearchRequest;
import com.homa.reservation.usecase.dto.ProviderSearchResponse;
import com.homa.reservation.usecase.port.in.ProviderSearcher;
import com.homa.reservation.usecase.port.out.ProviderCapacityRepository;
import java.time.Clock;
import java.time.Duration;
import java.util.Random;
import java.util.Set;

public final class SearchProviders implements ProviderSearcher {

    private final ProviderCapacityRepository capacities;
    private final Clock clock;
    private final Random random;

    public SearchProviders(ProviderCapacityRepository capacities, Clock clock, Random random) {
        this.capacities = capacities;
        this.clock = clock;
        this.random = random;
    }

    @Override
    public ProviderSearchResponse search(ProviderSearchRequest request) {
        ProviderSearch.TimeFilter time = request.startTime() == null
                ? null
                : new ProviderSearch.TimeFilter(request.startTime(), Duration.ofMinutes(request.durationMinutes()), request.helpers());
        ProviderSearch.Criteria criteria = new ProviderSearch.Criteria(request.city(), request.jobs() == null ? Set.of() : request.jobs(), time);
        return new ProviderSearchResponse(ProviderSearch.search(capacities.all(), criteria, clock.instant(), HomaValues.current(), random).stream()
                .map(r -> new ProviderSearchResponse.Provider(r.providerId(), r.hourlyRate(), r.travelFee(), r.total(), r.policy().name()))
                .toList());
    }
}
