package com.homa.reservation.usecase.dto;

public record CustomerCancellationRequest(String customerId, String reservationId) {}
