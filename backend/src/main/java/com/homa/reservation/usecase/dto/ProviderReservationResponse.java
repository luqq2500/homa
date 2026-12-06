package com.homa.reservation.usecase.dto;

public record ProviderReservationResponse(String reservationId, String status, int helpers, java.time.Instant jobStart, java.time.Instant jobEnd, java.util.Set<String> jobs, com.homa.kernel.Money total, java.time.Instant acceptBy, String customerName, String city, String address, String arrivalNote) {}
