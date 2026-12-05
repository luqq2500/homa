package com.homa.provider.usecase.dto;

import java.util.List;
import java.util.Set;

public record FindProvidersResponse(List<Entry> providers) {

    /** What the list shows of each provider. Money is in sen; {@code name} is the verified name of the person who runs it. */
    public record Entry(
            String providerId,
            String name,
            Set<String> jobs,
            long hourlyRateSen,
            long travelFeeSen,
            String acceptancePolicy) {}
}
