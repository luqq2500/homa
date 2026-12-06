package com.homa.reservation.usecase.dto;

public record AvailabilityRequest(String providerId, java.time.LocalDate date, long durationMinutes, int helpers) {}
