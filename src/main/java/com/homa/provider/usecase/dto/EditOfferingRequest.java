package com.homa.provider.usecase.dto;

import java.util.Set;

/**
 * Everything a provider sets in the offering at once. The notice, buffer, minimum helpers and minimum duration take
 * Homa's defaults when left out (OFFER-7 to OFFER-9). Money is in sen and times are in minutes.
 */
public record EditOfferingRequest(
        String signInProvider,
        String signInSubject,
        Set<String> jobs,
        Set<String> tools,
        Set<String> cities,
        long hourlyRateSen,
        long travelFeeSen,
        String acceptancePolicy,
        Integer minimumNoticeMinutes,
        Integer bufferMinutes,
        Integer minimumHelpers,
        Integer minimumDurationMinutes) {}
