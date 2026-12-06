package com.homa.provider.usecase.dto;

public record OfferingsRequest(String providerId, java.util.Set<String> jobs, java.util.Set<String> tools, java.util.Set<String> cities, com.homa.kernel.Money hourlyRate, com.homa.kernel.Money travelFee, String acceptancePolicy, Long minimumNoticeMinutes, Integer minimumHelpers, Long minimumDurationMinutes) {}
