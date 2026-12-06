package com.homa.reservation.usecase.dto;

public record ReservationCompletionRequest(String providerId, String reservationId, java.util.List<String> mediaIds) {}
