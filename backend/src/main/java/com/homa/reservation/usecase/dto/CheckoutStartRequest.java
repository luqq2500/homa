package com.homa.reservation.usecase.dto;

public record CheckoutStartRequest(String customerId, String providerId, java.util.Set<String> jobs, java.time.Instant startTime, long durationMinutes, int helpers) {}
