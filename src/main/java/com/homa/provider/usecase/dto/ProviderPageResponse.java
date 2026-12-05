package com.homa.provider.usecase.dto;

import java.util.Set;

/** A provider's page: its jobs, tools, hourly rate per helper, travel fee and acceptance policy (FIND-2). */
public record ProviderPageResponse(
        String providerId,
        String name,
        Set<String> jobs,
        Set<String> tools,
        long hourlyRateSen,
        long travelFeeSen,
        String acceptancePolicy) {}
