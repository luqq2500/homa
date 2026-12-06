package com.homa.reservation.usecase.dto;

public record ProviderSearchRequest(String city, java.util.Set<String> jobs, java.time.Instant startTime, Long durationMinutes, Integer helpers) {}
