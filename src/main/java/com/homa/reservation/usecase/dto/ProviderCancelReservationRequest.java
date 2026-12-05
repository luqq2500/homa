package com.homa.reservation.usecase.dto;

/** A provider cancels a Reserved reservation (HANDLE-2). {@code account} is the provider's signed-in account. */
public record ProviderCancelReservationRequest(String account, String reservationId) {}
