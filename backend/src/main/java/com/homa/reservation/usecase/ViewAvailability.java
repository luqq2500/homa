package com.homa.reservation.usecase;

import com.homa.reservation.domain.HomaValues;
import com.homa.reservation.usecase.dto.AvailabilityRequest;
import com.homa.reservation.usecase.dto.AvailabilityResponse;
import com.homa.reservation.usecase.exception.ProviderNotFound;
import com.homa.reservation.usecase.port.in.AvailabilityViewer;
import com.homa.reservation.usecase.port.out.ProviderCapacityRepository;
import java.time.Clock;
import java.time.Duration;

public final class ViewAvailability implements AvailabilityViewer {

    private final ProviderCapacityRepository capacities;
    private final Clock clock;

    public ViewAvailability(ProviderCapacityRepository capacities, Clock clock) {
        this.capacities = capacities;
        this.clock = clock;
    }

    @Override
    public AvailabilityResponse view(AvailabilityRequest request) {
        var capacity = capacities.find(request.providerId()).orElseThrow(() -> new ProviderNotFound("There is no provider " + request.providerId()));
        return new AvailabilityResponse(capacity.availableStarts(
                request.date(), Duration.ofMinutes(request.durationMinutes()), request.helpers(), clock.instant(), HomaValues.current()));
    }
}
