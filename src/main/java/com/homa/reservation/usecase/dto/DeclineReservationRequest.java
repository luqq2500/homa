package com.homa.reservation.usecase.dto;

/** A provider declines a Requested reservation (HANDLE-1). {@code account} is the provider's signed-in account. */
public record DeclineReservationRequest(String account, String reservationId) {}
